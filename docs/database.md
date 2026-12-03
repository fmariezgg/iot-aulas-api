# Base de datos

PostgreSQL 16+ con el esquema versionado por Flyway. **Las migraciones son la fuente de verdad**
(`src/main/resources/db/migration`); este documento explica el diseño y las decisiones, no duplica el SQL.
Hibernate solo valida (`ddl-auto=validate`): si una entidad y el esquema difieren, la aplicación no arranca.

## Migraciones

| Versión | Archivo | Contenido |
|---|---|---|
| V1 | `V1__baseline.sql` | Las 8 tablas originales tal como las generaba Hibernate: `app_user`, `building`, `classroom`, `device`, `reading`, `command`, `maintenance_request`, `schedule`. |
| V2 | `V2__integrity_and_metric_catalog.sql` | Unicidad (`lower(email)`, nombre de edificio, código de aula por edificio, tópico MQTT, nombre de dispositivo por aula), CHECK de dominio, `created_at`/`active`/`last_seen_at`, estado `RETIRED`, catálogo `metric_type` con FK desde `reading`, índices en FK. |
| V3 | `V3__telemetry_partitioning.sql` | `reading` particionada por mes sobre `recorded_at` (PK `(id, recorded_at)`), partición `DEFAULT`, `received_at`, `reading_latest` y `reading_hourly`. Migra las filas existentes. |
| V4 | `V4__roadmap_tables.sql` | `command` con ciclo de vida y `payload` JSONB, `maintenance_request` con `updated_at`/`resolved_at`, `schedule` con exclusión de solapamientos, y las tablas nuevas `alert_rule`, `alert`, `audit_log`. |

Nunca se edita una migración ya aplicada: los cambios van en una versión nueva.

## Modelo (14 tablas)

```mermaid
erDiagram
    building ||--o{ classroom : tiene
    classroom ||--o{ device : contiene
    classroom ||--o{ schedule : "bloques de uso"
    classroom ||--o{ maintenance_request : recibe
    app_user ||--o{ schedule : "docente"
    app_user ||--o{ command : emite
    app_user ||--o{ maintenance_request : "crea / se asigna"
    app_user ||--o{ alert_rule : crea
    app_user |o--o{ audit_log : "actor (SET NULL)"
    device ||--o{ reading : genera
    device ||--o{ reading_latest : resume
    device ||--o{ reading_hourly : agrega
    device ||--o{ command : recibe
    device |o--o{ maintenance_request : "opcional"
    device ||--o{ alert : dispara
    metric_type ||--o{ reading : cataloga
    metric_type ||--o{ alert_rule : "se evalua"
    alert_rule ||--o{ alert : genera
```

Áreas: Seguridad (`app_user`), Infraestructura (`building`, `classroom`), Dispositivos y telemetría
(`device`, `metric_type`, `reading`, `reading_latest`, `reading_hourly`), Control (`command`),
Operación (`maintenance_request`, `schedule`) y Alertas y auditoría (`alert_rule`, `alert`, `audit_log`).

## Decisiones de diseño

| Decisión | Elección | Motivo |
|---|---|---|
| Enums | `VARCHAR` + `CHECK` | Coincide con `EnumType.STRING`; agregar un valor es una migración simple (los tipos `ENUM` nativos son rígidos). |
| Tiempo | `TIMESTAMPTZ` | El código usa `Instant` (UTC). Los horarios de clase usan `TIME` local. |
| Rol de usuario | Una columna `role` | Respeta el modelo actual; si hiciera falta más de un rol se evoluciona a una tabla puente. |
| Borrado | Baja lógica (`active`, estado `RETIRED`) y FK `RESTRICT` | Se conserva el historial de lecturas, comandos y solicitudes. `audit_log.user_id` es `SET NULL`: la bitácora sobrevive al usuario. |
| Identificadores | `BIGINT` identity | Compatible con el código y los DTO existentes. |
| Compatibilidad | Cambios aditivos | Los endpoints actuales no cambian. |
| Unicidad de email | Índice único sobre `lower(email)` | Sin distinguir mayúsculas. |
| Métricas | Catálogo `metric_type` con rango válido | Reemplaza el texto libre de `reading.metric`; la API rechaza métricas desconocidas o fuera de rango (400). |

## Integridad: qué la garantiza cada capa

- **Base de datos:** unicidad, CHECK de dominio y de valores, `resolved_at` solo con estado `RESOLVED`/`CLOSED`, y la restricción de exclusión GiST que impide bloques de horario solapados por aula y día (los rangos son semiabiertos: 09:00–10:00 y 10:00–11:00 conviven).
- **API:** una violación de unicidad o de exclusión se traduce a **409** con un mensaje genérico (no filtra nombres de tablas ni constraints); otras violaciones de integridad devuelven 400.
- **Servicio (pendiente):** reglas que SQL no expresa, como que el docente de un horario tenga rol `TEACHER`, que el técnico asignado tenga el rol correcto o que quien emite un comando esté activo. Se implementarán con los servicios y endpoints de `schedule`, `maintenance_request` y `command`, que aún no existen.

## Telemetría: particionado, agregados y retención

La tabla `reading` concentra casi todo el volumen. En cada lectura, en una sola transacción, el servicio inserta en
`reading`, hace upsert en `reading_latest` (una fila por dispositivo y métrica; una lectura tardía **no** pisa un valor
más reciente) y actualiza `device.last_seen_at` con la hora de recepción del servidor.

| Dato | Granularidad | Retención | Mecanismo |
|---|---|---|---|
| `reading` (crudo) | Cada medición | 90 días | Partición mensual; se crean por adelantado y se eliminan con `DETACH` + `DROP` (sin `DELETE` masivo). |
| `reading_hourly` | 1 hora | 2 años | Job horario que recalcula los buckets desde el crudo (`INSERT ... ON CONFLICT DO UPDATE`): repetirlo no duplica. |
| `reading_latest` | Último valor | Permanente | Upsert en cada ingesta. |
| `audit_log` | Evento | 1 año (objetivo) | **Pendiente:** aún no hay job de purga. |

El job (`app.telemetry.maintenance.*`) tiene tres tareas programadas: crear particiones futuras, agregar por hora y
aplicar retención. Cada una toma un *advisory lock* de PostgreSQL para que dos instancias no la ejecuten a la vez.
Antes de borrar una partición se recalculan sus agregados, así una caída larga del job no pierde historial.

| Propiedad | Valor por defecto |
|---|---|
| `raw-retention-days` | 90 |
| `hourly-retention-days` | 730 |
| `partitions-ahead-months` | 2 |
| `aggregation-window-hours` | 48 |
| `scheduling-enabled` | `true` (las pruebas lo desactivan) |

Cosas a tener en cuenta:

- Una lectura con `recorded_at` fuera de toda partición cae en `reading_default`; el job registra un WARN si esa partición tiene filas. Si ya hay filas de un mes futuro en `DEFAULT`, PostgreSQL impide crear esa partición hasta moverlas.
- `DETACH PARTITION` toma un bloqueo breve sobre `reading` (no puede ser `CONCURRENTLY` dentro de una transacción). Es aceptable para un job nocturno.
- La migración V3 copia todas las filas de `reading` bajo bloqueo. Con el volumen actual es inmediato; con una tabla grande en producción requiere una ventana planificada.

## Dimensionamiento (supuestos de planificación, no mediciones)

| Supuesto / cálculo | Valor |
|---|---|
| Aulas monitoreadas | 40 |
| Dispositivos por aula | 5 (total 200) |
| Frecuencia | 1 lectura por minuto por dispositivo |
| Lecturas por día | 200 × 1440 = 288 000 |
| Lecturas por año | ≈ 105 millones |
| Tamaño por fila (datos + índice) | ≈ 150 bytes |
| Crudo con retención de 90 días | ≈ 25,9 millones de filas ≈ 3,9 GB |
| `reading_hourly` (2 años) | 200 × 24 × 730 ≈ 3,5 millones de filas ≈ 0,3 GB |

Con esa retención el volumen cabe en una sola instancia de PostgreSQL; el particionado se justifica sobre todo por la
purga barata y el mantenimiento, no por el tamaño total. Ajustar con datos reales del campus.

## Riesgos y alternativas descartadas

- **Partición del mes siguiente sin crear:** mitigado con la partición `DEFAULT`, el job con 2 meses de antelación y el WARN.
- **Diferencias H2 / PostgreSQL:** las pruebas corren contra PostgreSQL real con Testcontainers; H2 ya no se usa.
- **Catálogo que rechaza un sensor nuevo:** dar de alta la métrica en `metric_type` antes de desplegar el dispositivo.
- **Lecturas duplicadas por reintentos MQTT:** opcional, una restricción única `(device_id, metric, recorded_at)` por partición si el firmware reenvía.
- **Migraciones sobre datos sucios:** V2 y V4 fallan a propósito si hay duplicados, valores fuera de dominio o horarios solapados heredados, en lugar de borrar filas.
- **Descartadas:** TimescaleDB (dependencia operativa extra; es la evolución natural si el volumen supera lo estimado), InfluxDB u otra base de series de tiempo (obliga a mantener dos motores), MongoDB (el dominio es muy relacional), mantener H2/SQLite (no sirve para concurrencia de ingesta ni operación continua) y roles N:M (`user_role`, sin necesidad actual).

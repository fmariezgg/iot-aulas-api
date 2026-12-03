# Feature: postgresql-flyway-schema

Objetivo: adoptar la propuesta de base de datos (PostgreSQL 16+, Flyway, 14 tablas) de forma incremental, sin romper los endpoints actuales. Issues: #8 (epic), #1 a #7.

Rama: `feat/postgresql-flyway`. Stack: Spring Boot 4.1.1, Java 17, Maven.
TDD: off (fuente: sin configuración del proyecto); runner: `./mvnw test`.
Decisiones del usuario: Flyway (no `ddl-auto`), Testcontainers (Docker disponible), documentación y issues en español, lo ya existente no se reescribe.
Estrategia de entrega: ask-on-risk; pronóstico ~1500 líneas, se parte en PR encadenados por fase.

## Tareas
- [x] T1 (#1, #2, #6 base) Dependencias, perfiles, V1 baseline, Testcontainers, `ddl-auto=validate`, pruebas existentes sobre PostgreSQL (ea99733, fdb3773, 0693a0e)
- [x] T2 (#3) V2 integridad, campos nuevos, `RETIRED`, `metric_type`, 409/400 en servicio, pruebas (9b5b346, e30c6e4)
- [x] T3 (#4) V3 particionado, `reading_latest`, `reading_hourly`, job de retención, pruebas (1ee9a49, b52b34b, 42e3db2)
- [x] T4 (#5) V4 comandos, horarios con exclusión, alertas, auditoría, pruebas (4263335, a3732ff)
- [x] T5 (#6, #7) Pruebas de reglas de BD restantes y documentación (README, `docs/database.md`)
- [ ] T6 Propuesta de interfaz gráfica (siguiente feature, fuera de este alcance)

## Progreso / evidencia
Ruta: T1 a T3 con un escritor delegado por tarea; T4 y T5 en línea por decisión del usuario.
- T1: `./mvnw test` verificado por el parent: 14 pruebas, 0 fallos sobre PostgreSQL 16 (Testcontainers). Flyway 12.4.0, driver 42.7.13 y Testcontainers 2.0.5 vienen del BOM de Boot 4.1.1. `spring.profiles.default=dev`; prod exige `SPRING_PROFILES_ACTIVE=prod` y `DB_URL`/`DB_USERNAME`/`DB_PASSWORD`. Los commits 1 y 2 no son verdes por separado (sin datasource hasta el 3).
- T2: `./mvnw test` verificado por el parent sobre el estado final: 26 pruebas (ApiIntegrationTest 22, DatabaseIntegrityTest 4), 0 fallos. Decisiones: `created_at` con `@PrePersist` y DEFAULT en BD; 409 por SQLState 23505 con mensaje genérico; otras violaciones de integridad devuelven 400; métrica con coincidencia exacta tras trim (solo la migración normaliza a minúsculas los datos antiguos). Riesgo: V2 solo se probó sobre esquema vacío; con duplicados previos falla a propósito.
- T3: `./mvnw test` verificado por el parent: 46 pruebas, 0 fallos. Spike: `ddl-auto=validate` SÍ acepta la tabla particionada (control negativo: cambiar un tipo en V3 hace fallar el arranque). Job de mantenimiento con advisory locks, agregación idempotente y retención con DETACH+DROP (re-agrega antes de borrar). Riesgos: ruta con scheduler habilitado no ejercitada en pruebas; lecturas muy antiguas van a la partición DEFAULT; V3 copia todas las filas bajo lock (aceptable por el volumen actual).
- T4: `./mvnw test` ejecutado por el parent: 58 pruebas, 0 fallos (RoadmapSchemaTest 10, V4MigrationTest 2 nuevas). V4: `payload` a JSONB conservando JSON válido y envolviendo texto libre como cadena JSON; `updated_at` heredado de `created_at`; exclusión GiST (SQLState 23P01 mapeado a 409). V4 falla a propósito con horarios solapados heredados (probado). DIFERIDO: las reglas de servicio (rol TEACHER del docente, rol del técnico, emisor activo) porque aún no existen los servicios/endpoints de schedule, maintenance_request y command que las alojarían; también la purga periódica de `audit_log`.
- T5: las pruebas de reglas de BD del issue #6 ya quedaron cubiertas en T2-T4. Documentación: `docs/database.md` (diagrama mermaid, decisiones, retención, dimensionamiento con supuestos) y README actualizado (Flyway, Docker, perfiles).

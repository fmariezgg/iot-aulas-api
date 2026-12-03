# iot-aulas-api

> Aulas inteligentes, una sola API REST: monitorea sensores, controla dispositivos y mantén cada aula bajo control.

API REST para monitorear y administrar dispositivos IoT instalados en aulas universitarias
(edificios, aulas, dispositivos y lecturas de sensores). Construida con Spring Boot siguiendo la
guía de la Sesión 8: **DTO con Bean Validation** y **paginación con Spring Data JPA**.

## La idea en 30 segundos

- **Problema:** el equipamiento de las aulas (luces, aire acondicionado, proyectores, sensores) se
  gestiona a mano y nadie ve lo que ocurre en cada aula.
- **Propuesta:** los dispositivos publican telemetría (MQTT) a un backend Spring Boot que guarda las
  lecturas y las expone mediante una API REST protegida para docentes, técnicos y administradores.
- **Este repositorio:** el núcleo de la API: modelo de datos, arquitectura por capas, validación de
  DTO y paginación. MQTT y JWT vienen después (ver Hoja de ruta).

## Tecnologías

- Java 17, Maven (wrapper incluido)
- Spring Boot 4.1.1 (Web, Validation, Data JPA)
- PostgreSQL 16+ con migraciones versionadas de Flyway (el esquema ya no lo genera Hibernate)
- Testcontainers para ejecutar las pruebas contra PostgreSQL real

## Ejecución

Requisitos: Java 17 y Docker (para la base de datos local y para las pruebas).

```bash
docker compose up -d       # PostgreSQL 16 local (puerto 5432)
./mvnw spring-boot:run     # sirve en http://localhost:9090 (perfil dev por defecto)
./mvnw test                # pruebas MockMvc y de base de datos; requiere Docker en ejecución
```

Flyway aplica las migraciones al arrancar y Hibernate solo valida el esquema (`ddl-auto=validate`).

### Interfaz web y datos de demostración

La aplicación sirve una interfaz web en español en `http://localhost:9090/` (archivos estáticos en
`src/main/resources/static`, sin paso de compilación ni CDN). Para verla con datos de ejemplo:

```bash
SPRING_PROFILES_ACTIVE=dev,demo ./mvnw spring-boot:run
```

El perfil `demo` carga un campus de muestra (2 edificios, 5 aulas, 27 dispositivos, usuarios de cada rol,
horarios, lecturas recientes, reglas de alerta, una alerta abierta, solicitudes de mantenimiento y comandos).
Solo se ejecuta si la base está vacía y nunca en el perfil por defecto. Los usuarios de ejemplo comparten
la contraseña `demo12345` (solo existe con el perfil `demo`).

Todavía no hay inicio de sesión: la interfaz tiene un selector **Actuar como** (arriba a la derecha) que
elige el usuario con el que se registran las acciones que lo requieren (crear solicitudes, emitir comandos,
reconocer alertas). La autenticación con JWT sigue en la hoja de ruta.

### Perfiles y configuración

| Perfil | Uso | Conexión |
|--------|-----|----------|
| `dev` (por defecto) | Desarrollo local | `DB_URL`, `DB_USERNAME` y `DB_PASSWORD` son opcionales: tienen valores de desarrollo que coinciden con `docker-compose.yml`. |
| `prod` | Producción (`SPRING_PROFILES_ACTIVE=prod`) | `DB_URL`, `DB_USERNAME` y `DB_PASSWORD` son obligatorias y no tienen valor por defecto. |

Las credenciales nunca se versionan; en producción llegan por variables de entorno.

## Base de datos

El modelo tiene 14 tablas (edificios, aulas, dispositivos, lecturas particionadas por mes, último valor y
agregados por hora, comandos, solicitudes de mantenimiento, horarios, alertas y auditoría). El diseño, las
decisiones, la retención de datos y los supuestos de dimensionamiento están en
[`docs/database.md`](docs/database.md). Las migraciones están en `src/main/resources/db/migration`.

## Endpoints

Todas las rutas cuelgan de `/api`. Las listas son paginadas (ver abajo).

| Recurso | Rutas |
|---------|-------|
| Edificios | `POST /buildings`, `GET /buildings`, `GET /buildings/{id}` |
| Aulas | `POST /classrooms`, `GET /classrooms?buildingId=`, `GET /classrooms/{id}` |
| Dispositivos | `POST /devices`, `GET /devices?classroomId=`, `GET /devices/{id}`, `PATCH /devices/{id}/status` (incluye `RETIRED`, auditado) |
| Lecturas | `POST /devices/{id}/readings`, `GET /devices/{id}/readings` (más recientes primero), `GET /devices/{id}/latest` (valor actual por métrica) |
| Catálogo de métricas | `GET /metric-types` |
| Usuarios | `POST /users`, `GET /users?role=`, `GET /users/{id}`, `PATCH /users/{id}/active` |
| Horarios | `POST /schedules`, `GET /schedules?classroomId=&teacherId=`, `DELETE /schedules/{id}` |
| Mantenimiento | `POST /maintenance-requests`, `GET /maintenance-requests?status=&assignedTo=&classroomId=`, `PATCH /maintenance-requests/{id}/status`, `PATCH /maintenance-requests/{id}/assign` |
| Comandos | `POST /commands`, `GET /commands?deviceId=&status=`, `PATCH /commands/{id}/status` |
| Reglas de alerta | `POST /alert-rules`, `GET /alert-rules`, `PATCH /alert-rules/{id}/active` |
| Alertas | `GET /alerts?open=&deviceId=`, `PATCH /alerts/{id}/acknowledge`, `PATCH /alerts/{id}/resolve` |
| Panel | `GET /dashboard` |
| Auditoría | `GET /audit-log?entityType=` |

Reglas de negocio que valida la API (más allá de lo que expresa SQL): el docente de un horario debe ser un
usuario activo con rol `TEACHER`; el técnico asignado, `TECHNICIAN`; quien emite un comando debe estar activo y
el dispositivo ser un actuador no retirado; las transiciones de estado de comandos y solicitudes son válidas
solo en el orden definido. Las alertas se evalúan dentro de la transacción que guarda la lectura y no se
duplican mientras haya una abierta para la misma regla y dispositivo.

Paginación: `page` vale 0 por defecto, `size` vale 10 por defecto y debe estar entre 1 y 50.
Las respuestas de listas usan `{content, page, size, totalElements, totalPages, first, last}`.

## Arquitectura

```
controller  (solo HTTP y DTO, delega)
   -> service     (mapeo entidad <-> DTO, reglas de negocio, 404 si falta un padre)
      -> repository (Spring Data JPA)
         -> model   (entidades JPA, nunca expuestas por la API)
```

Los errores se manejan de forma centralizada en `GlobalExceptionHandler`: 400 por validación (con un mapa de
errores por campo), 400 por JSON mal formado o por regla de negocio, 404 por recurso no encontrado y 409 por
conflicto (duplicados o solapamientos). Cada error lleva una propiedad `code` estable (`VALIDATION`, `NOT_FOUND`,
`CONFLICT`, `TEACHER_REQUIRED`, `INVALID_TRANSITION`…) que la interfaz traduce al español.

La tabla `audit_log` se purga a diario según `app.audit.retention-days` (365 por defecto).

## Hoja de ruta (aún no implementado)

- Autenticación y autorización con JWT / Spring Security
- Listener MQTT (lecturas) y publicador (comandos a dispositivos)
- Documentación OpenAPI / Swagger

## Postman

Importa `postman/iot-aulas-api.postman_collection.json` (URL base `http://localhost:9090`).
Ejecuta las peticiones en orden: POST válido, POST inválido, GET página 0, GET página 1, GET con otro tamaño.
Ejecuta antes la petición "Setup" varias veces para que la lista tenga suficientes registros que paginar.

## Análisis de la Sesión 8

**1. Que problema evito el uso de DTO?**
Evita exponer las entidades JPA directamente en la API. Con DTO el contrato JSON queda
desacoplado del modelo de base de datos: se pueden cambiar tablas o relaciones sin romper
a los clientes, no se filtran campos internos (por ejemplo `password_hash` del usuario), se
evitan referencias circulares y cargas perezosas al serializar, y el cliente solo puede
enviar los campos permitidos (asi se previene el *mass assignment*). Ademas, las reglas de
Bean Validation se definen sobre el DTO de entrada sin contaminar la entidad.

**2. Responsabilidad de cada capa**
- **Controller**: recibe la peticion HTTP, valida el DTO con `@Valid`, delega en el servicio y
  devuelve el codigo de estado y el DTO de respuesta. No contiene logica de negocio.
- **Service**: contiene las reglas de negocio (por ejemplo, verificar que el edificio exista
  antes de crear un aula), convierte entre DTO y entidad, define las transacciones y lanza
  excepciones de dominio (`NotFoundException`).
- **Repository**: acceso a datos con Spring Data JPA; consulta y persiste entidades, y
  resuelve la paginacion y el orden en la base de datos.

**3. Ventaja de la paginacion**
Evita cargar y transferir todos los registros en una sola respuesta. Reduce el consumo de
memoria, el tiempo de respuesta y el ancho de banda, mantiene la API estable cuando la tabla
crece (por ejemplo, miles de lecturas de sensores) y permite al cliente navegar por paginas
con metadatos (`totalElements`, `totalPages`, `first`, `last`). Como la paginacion se
delega al repositorio (`Pageable`), la base de datos solo devuelve las filas necesarias.

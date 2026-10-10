# iot-aulas-api

> Smart classrooms, one REST API: monitor sensors, track devices and keep every room under control.

REST API to monitor and manage IoT devices installed in university classrooms
(buildings, classrooms, devices, sensor readings). Built with Spring Boot following the
Session 8 guide: **DTOs with Bean Validation** and **pagination with Spring Data JPA**.

## The idea in 30 seconds

- **Problem:** classroom equipment (lights, AC, projectors, sensors) is managed by hand and nobody
  sees what is happening in each room.
- **Proposal:** devices publish telemetry (MQTT) to a Spring Boot backend that stores readings and
  exposes them through a secured REST API for teachers, technicians and admins.
- **This repo:** the API core: data model, layered architecture, DTO validation and pagination.
  MQTT and JWT are next (see Roadmap).

## Stack

- Java 17, Maven (wrapper included)
- Spring Boot 4.1.1 (Web, Validation, Data JPA)
- H2 in-memory database (development only, data is lost on restart)

## Run

```bash
./mvnw spring-boot:run     # serves on http://localhost:9090
./mvnw test                # runs the MockMvc test suite
```

The H2 console is disabled and the schema is generated with `ddl-auto=update`.

## Endpoints

| Method | Path | Description |
|--------|------|-------------|
| POST | `/api/buildings` | Create a building |
| GET | `/api/buildings?page=0&size=10` | List buildings (paginated) |
| GET | `/api/buildings/{id}` | Get a building |
| POST | `/api/classrooms` | Create a classroom (needs `buildingId`) |
| GET | `/api/classrooms?page=0&size=10&buildingId=1` | List classrooms (paginated, optional filter) |
| GET | `/api/classrooms/{id}` | Get a classroom |
| POST | `/api/devices` | Create a device (needs `classroomId`) |
| GET | `/api/devices?page=0&size=10` | List devices (paginated) |
| GET | `/api/devices/{id}` | Get a device |
| POST | `/api/devices/{id}/readings` | Register a reading for a device |
| GET | `/api/devices/{id}/readings?page=0&size=10` | List readings, newest first (paginated) |

Pagination: `page` defaults to 0, `size` defaults to 10 and must be between 1 and 50.
List responses use `{content, page, size, totalElements, totalPages, first, last}`.

## Architecture

```
controller  (HTTP + DTOs only, delegates)
   -> service     (entity <-> DTO mapping, business rules, 404 on missing parents)
      -> repository (Spring Data JPA)
         -> model   (JPA entities, never exposed by the API)
```

Errors are handled centrally by `GlobalExceptionHandler` (400 validation with a field
error map, 400 malformed JSON, 404 not found).

## Roadmap (not implemented yet)

- Authentication and authorization with JWT / Spring Security
- MQTT listener (readings) and publisher (device commands)
- OpenAPI / Swagger documentation
- Commands, maintenance requests, schedules and users endpoints (entities already exist)

## Postman

Import `postman/iot-aulas-api.postman_collection.json` (base URL `http://localhost:9090`).
Run the requests in order: valid POST, invalid POST, GET page 0, GET page 1, GET with a different size.
Run the "Setup" request a few times first so the list has enough records to paginate.

## Session 8 analysis (Spanish)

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

# iot-aulas-api

REST API to monitor and manage IoT devices installed in university classrooms
(buildings, classrooms, devices, sensor readings). It is the base implementation of
the project proposal in `docs/propuesta_iot_aulas.docx`, built while following the
Session 8 guide (DTOs, Bean Validation and pagination).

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

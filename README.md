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

| Método | Ruta | Descripción |
|--------|------|-------------|
| POST | `/api/buildings` | Crear un edificio |
| GET | `/api/buildings?page=0&size=10` | Listar edificios (paginado) |
| GET | `/api/buildings/{id}` | Obtener un edificio |
| POST | `/api/classrooms` | Crear un aula (requiere `buildingId`) |
| GET | `/api/classrooms?page=0&size=10&buildingId=1` | Listar aulas (paginado, filtro opcional) |
| GET | `/api/classrooms/{id}` | Obtener un aula |
| POST | `/api/devices` | Crear un dispositivo (requiere `classroomId`) |
| GET | `/api/devices?page=0&size=10` | Listar dispositivos (paginado) |
| GET | `/api/devices/{id}` | Obtener un dispositivo |
| POST | `/api/devices/{id}/readings` | Registrar una lectura de un dispositivo |
| GET | `/api/devices/{id}/readings?page=0&size=10` | Listar lecturas, las más recientes primero (paginado) |

Paginación: `page` vale 0 por defecto, `size` vale 10 por defecto y debe estar entre 1 y 50.
Las respuestas de listas usan `{content, page, size, totalElements, totalPages, first, last}`.

## Arquitectura

```
controller  (solo HTTP y DTO, delega)
   -> service     (mapeo entidad <-> DTO, reglas de negocio, 404 si falta un padre)
      -> repository (Spring Data JPA)
         -> model   (entidades JPA, nunca expuestas por la API)
```

Los errores se manejan de forma centralizada en `GlobalExceptionHandler` (400 por validación con
un mapa de errores por campo, 400 por JSON mal formado, 404 por recurso no encontrado).

## Hoja de ruta (aún no implementado)

- Autenticación y autorización con JWT / Spring Security
- Listener MQTT (lecturas) y publicador (comandos a dispositivos)
- Documentación OpenAPI / Swagger
- Endpoints de comandos, solicitudes de mantenimiento, horarios, alertas y usuarios (las entidades y el esquema ya existen)
- Reglas de servicio que SQL no expresa (rol del docente y del técnico, emisor de comandos activo)
- Purga periódica de `audit_log`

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

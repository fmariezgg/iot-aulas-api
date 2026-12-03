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
- [ ] T4 (#5) V4 comandos, horarios con exclusión, alertas, auditoría, pruebas
- [ ] T5 (#6, #7) Pruebas de reglas de BD restantes y documentación (README, `docs/database.md`)
- [ ] T6 Propuesta de interfaz gráfica (siguiente feature, fuera de este alcance)

## Progreso / evidencia
Ruta: un escritor delegado por tarea.
- T1: `./mvnw test` verificado por el parent: 14 pruebas, 0 fallos sobre PostgreSQL 16 (Testcontainers). Flyway 12.4.0, driver 42.7.13 y Testcontainers 2.0.5 vienen del BOM de Boot 4.1.1. `spring.profiles.default=dev`; prod exige `SPRING_PROFILES_ACTIVE=prod` y `DB_URL`/`DB_USERNAME`/`DB_PASSWORD`. Los commits 1 y 2 no son verdes por separado (sin datasource hasta el 3).
- T2: `./mvnw test` verificado por el parent sobre el estado final: 26 pruebas (ApiIntegrationTest 22, DatabaseIntegrityTest 4), 0 fallos. Decisiones: `created_at` con `@PrePersist` y DEFAULT en BD; 409 por SQLState 23505 con mensaje genérico; otras violaciones de integridad devuelven 400; métrica con coincidencia exacta tras trim (solo la migración normaliza a minúsculas los datos antiguos). Riesgo: V2 solo se probó sobre esquema vacío; con duplicados previos falla a propósito.
- T3: `./mvnw test` verificado por el parent: 46 pruebas, 0 fallos. Spike: `ddl-auto=validate` SÍ acepta la tabla particionada (control negativo: cambiar un tipo en V3 hace fallar el arranque). Job de mantenimiento con advisory locks, agregación idempotente y retención con DETACH+DROP (re-agrega antes de borrar). Riesgos: ruta con scheduler habilitado no ejercitada en pruebas; lecturas muy antiguas van a la partición DEFAULT; V3 copia todas las filas bajo lock (aceptable por el volumen actual).

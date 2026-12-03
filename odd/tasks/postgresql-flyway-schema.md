# Feature: postgresql-flyway-schema

Objetivo: adoptar la propuesta de base de datos (PostgreSQL 16+, Flyway, 14 tablas) de forma incremental, sin romper los endpoints actuales. Issues: #8 (epic), #1 a #7.

Rama: `feat/postgresql-flyway`. Stack: Spring Boot 4.1.1, Java 17, Maven.
TDD: off (fuente: sin configuración del proyecto); runner: `./mvnw test`.
Decisiones del usuario: Flyway (no `ddl-auto`), Testcontainers (Docker disponible), documentación y issues en español, lo ya existente no se reescribe.
Estrategia de entrega: ask-on-risk; pronóstico ~1500 líneas, se parte en PR encadenados por fase.

## Tareas
- [ ] T1 (#1, #2, #6 base) Dependencias, perfiles, V1 baseline, Testcontainers, `ddl-auto=validate`, pruebas existentes sobre PostgreSQL
- [ ] T2 (#3) V2 integridad, campos nuevos, `RETIRED`, `metric_type`, 409/400 en servicio, pruebas
- [ ] T3 (#4) V3 particionado, `reading_latest`, `reading_hourly`, job de retención, pruebas
- [ ] T4 (#5) V4 comandos, horarios con exclusión, alertas, auditoría, pruebas
- [ ] T5 (#6, #7) Pruebas de reglas de BD restantes y documentación (README, `docs/database.md`)
- [ ] T6 Propuesta de interfaz gráfica (siguiente feature, fuera de este alcance)

## Progreso / evidencia
Ruta: un escritor delegado por tarea.

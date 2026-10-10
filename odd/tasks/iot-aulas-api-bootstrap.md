# Feature: iot-aulas-api-bootstrap

Objective: public Spring Boot repo implementing the base of `docs/propuesta_iot_aulas.docx` and the Session 8 guide (DTOs + pagination).

Stack: Spring Boot 4.1.1, Java 17, Maven, Spring Data JPA, H2 (dev), package `ni.edu.uam.iotaulas`.
TDD: off (source: no project config); runner: `./mvnw test`.

## Tasks
- [ ] T1 Scaffold: pom, application class, config, README, .gitignore (commit)
- [ ] T2 Data layer: 8 JPA entities + Spring Data repositories
- [ ] T3 Business + presentation: Building/Classroom/Device/Reading slices with DTOs (@Valid), services, controllers, GlobalExceptionHandler
- [ ] T4 Pagination: Pageable on list endpoints (default page 0, size 10, max 50), paged response DTO
- [ ] T5 Tests (MockMvc) for valid POST, invalid POST, page 0/1, different size
- [ ] T6 Postman collection + README with Session 8 analysis answers
- [ ] T7 Publish: public GitHub repo, push (needs user OK on push)

## Out of scope (roadmap in README)
JWT/Spring Security, MQTT listener/publisher, OpenAPI.

## Progress / evidence
(none yet)

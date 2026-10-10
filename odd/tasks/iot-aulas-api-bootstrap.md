# Feature: iot-aulas-api-bootstrap

Objective: public Spring Boot repo implementing the base of the IoT classrooms project proposal and the Session 8 guide (DTOs + pagination).

Stack: Spring Boot 4.1.1, Java 17, Maven, Spring Data JPA, H2 (dev), package `ni.edu.uam.iotaulas`.
TDD: off (source: no project config); runner: `./mvnw test`.

## Tasks
- [x] T1 Scaffold: pom, application class, config, README, .gitignore (commit) (commit eef373c)
- [x] T2 Data layer: 8 JPA entities + Spring Data repositories (commit fd0cc20)
- [x] T3 Business + presentation: Building/Classroom/Device/Reading slices with DTOs (@Valid), services, controllers, GlobalExceptionHandler (commit 2957943)
- [x] T4 Pagination: Pageable on list endpoints (default page 0, size 10, max 50), paged response DTO (commit 10f91b3)
- [x] T5 Tests (MockMvc) for valid POST, invalid POST, page 0/1, different size (commit 07291d1)
- [x] T6 Postman collection + README with Session 8 analysis answers (commit f7d61a3)
- [x] T8 Review fixes: single source of pagination defaults (0badcb5), composite index on reading(device_id, recorded_at) (36a404b), JsonPath id parsing in tests (295ac6f), negative page + device validation tests (fd69ecd)
- [ ] T7 Publish: public GitHub repo, push (needs user OK on push)

## Out of scope (roadmap in README)
JWT/Spring Security, MQTT listener/publisher, OpenAPI.

## Progress / evidence
Route: delegated writer (single writer for T1-T6).
- `./mvnw -q test`: pass, 11 tests, 0 failures/errors (ApiIntegrationTest, MockMvc).
- `./mvnw spring-boot:run` + curl on :9090: POST /api/buildings -> 201; GET ?page=0&size=1 -> paged JSON; invalid POST -> 400 with field errors; app stopped.
- T7 pending (needs user OK to create repo and push).
- T8: `./mvnw -q test`: pass after each commit; final run 14 tests, 0 failures/errors.

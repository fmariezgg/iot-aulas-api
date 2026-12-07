# Feature: web-ui-and-domain-api

Objetivo: API completa del dominio y una interfaz web funcional en español, para tener la aplicación terminada y demostrable. Issues: #18 (epic), #10 a #17.

Rama: `feat/web-ui`. Stack: Spring Boot 4.1.1, Java 17, PostgreSQL + Flyway (feature anterior mergeada en #9).
TDD: off (fuente: sin configuración del proyecto); runner: `./mvnw test` (requiere Docker).
Decisiones del usuario: opción B (API de todo el dominio + interfaz), sin login (JWT en la hoja de ruta), "actuar como" para elegir usuario, UI en español, verificación en el navegador con Chrome. T4/T5 de la feature anterior se hicieron en línea por pedido del usuario; se mantiene el trabajo en línea.
Decisiones técnicas: interfaz estática en `src/main/resources/static` (HTML/CSS/JS sin build ni CDN obligatorio); hash de contraseña con `spring-security-crypto` (BCrypt); datos de demostración solo con el perfil `demo`.
Entrega: push y merge requieren autorización del usuario (la anterior no se extiende a esta rama).

## Tareas
- [x] T1 (#10) Usuarios (8f349a7, 153eae8)
- [x] T2 (#11) Horarios (c94bdf9)
- [x] T3 (#12) Mantenimiento (ad47146)
- [x] T4 (#13) Comandos (6603df2)
- [x] T5 (#14) Reglas y alertas con evaluación en la ingesta (7f72faa)
- [x] T6 (#15) Panel, último valor, estado de dispositivo, auditoría y purga (0105adb)
- [x] T7 (#16) Datos de demostración (perfil `demo`)
- [x] T8 (#17) Interfaz web (f0e456a)
- [x] T9 Verificación de punta a punta en el navegador, README y documento de seguimiento
- [x] T10 Documento de propuesta de interfaz con mockups (`docs/interfaz.md`)

## Progreso / evidencia
- T1-T7 (backend): `./mvnw test` ejecutado por el parent tras cada tarea; estado actual 99 pruebas, 0 fallos. Reglas de #5 implementadas en servicios: docente TEACHER activo, técnico TECHNICIAN activo, emisor de comandos activo, dispositivo ACTUATOR no RETIRED, dispositivo del aula. Errores de dominio con `code` estable (BusinessRuleException) para que la UI los traduzca. Alertas evaluadas en la transacción de ingesta, sin duplicar mientras haya una abierta. Se añadió `GET /api/metric-types` (la UI necesita el catálogo) y filtro `classroomId` en `GET /api/devices`. Purga de `audit_log` con `app.audit.retention-days` (365).
- T8/T9 (UI): verificada en Chrome contra la app con perfil dev,demo (PostgreSQL 16 en Docker). 11 rutas renderizan sin errores de consola; flujos probados: horario solapado (409 -> mensaje en español), rango de horas inválido, usuario con datos inválidos y duplicado, alta de usuario (el selector "Actuar como" se refresca), reconocer y resolver alerta, lectura manual de 35 C -> valor actual + alerta nueva, comando con JSON inválido, comando creado y enviado, técnico asignado. T10: `docs/interfaz.md` contrastado contra el código de cada página. Con Docker encendido, `./mvnw test`: 99 pruebas, 0 fallos. Pendiente: push/merge (requiere autorización).

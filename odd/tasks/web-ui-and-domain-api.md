# Feature: web-ui-and-domain-api

Objetivo: API completa del dominio y una interfaz web funcional en español, para tener la aplicación terminada y demostrable. Issues: #18 (epic), #10 a #17.

Rama: `feat/web-ui`. Stack: Spring Boot 4.1.1, Java 17, PostgreSQL + Flyway (feature anterior mergeada en #9).
TDD: off (fuente: sin configuración del proyecto); runner: `./mvnw test` (requiere Docker).
Decisiones del usuario: opción B (API de todo el dominio + interfaz), sin login (JWT en la hoja de ruta), "actuar como" para elegir usuario, UI en español, verificación en el navegador con Chrome. T4/T5 de la feature anterior se hicieron en línea por pedido del usuario; se mantiene el trabajo en línea.
Decisiones técnicas: interfaz estática en `src/main/resources/static` (HTML/CSS/JS sin build ni CDN obligatorio); hash de contraseña con `spring-security-crypto` (BCrypt); datos de demostración solo con el perfil `demo`.
Entrega: push y merge requieren autorización del usuario (la anterior no se extiende a esta rama).

## Tareas
- [ ] T1 (#10) Usuarios
- [ ] T2 (#11) Horarios
- [ ] T3 (#12) Mantenimiento
- [ ] T4 (#13) Comandos
- [ ] T5 (#14) Reglas y alertas con evaluación en la ingesta
- [ ] T6 (#15) Panel, último valor, estado de dispositivo, auditoría y purga
- [ ] T7 (#16) Datos de demostración (perfil `demo`)
- [ ] T8 (#17) Interfaz web
- [ ] T9 Verificación de punta a punta en el navegador, README y documento de seguimiento
- [ ] T10 Documento de propuesta de interfaz con mockups (después, a pedido del usuario)

## Progreso / evidencia

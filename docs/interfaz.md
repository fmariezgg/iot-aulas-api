# Propuesta de interfaz

Interfaz web en español servida como archivos estáticos desde `src/main/resources/static`
(HTML/CSS/JS sin paso de compilación). Este documento describe su estructura y muestra
mockups de las pantallas principales. Los mockups son esquemas; la referencia final es la
aplicación corriendo con `--spring.profiles.active=dev,demo`.

## Principios

- **Una sola página, rutas por hash** (`#/panel`, `#/aulas`, ...): sin recargas y sin servidor de rutas.
- **Sin login por ahora.** Un selector "Actuar como" elige el usuario con el que se registran las
  acciones (auditoría, comandos, reconocimiento de alertas). La autenticación JWT está en la hoja de ruta.
- **Errores de dominio traducidos.** La API devuelve un `code` estable y la UI lo muestra en español.
- **Accesible y responsive:** etiquetas ARIA, foco gestionado, menú lateral colapsable en pantallas pequeñas.

## Mapa de navegación

| Grupo | Ruta | Pantalla |
|---|---|---|
| — | `#/panel` | Panel con indicadores |
| Infraestructura | `#/edificios` | Edificios |
| | `#/aulas` | Aulas |
| | `#/dispositivos` | Dispositivos y últimas lecturas |
| Operación | `#/horarios` | Horarios de aulas |
| | `#/mantenimiento` | Solicitudes de mantenimiento |
| | `#/comandos` | Comandos a actuadores |
| | `#/alertas` | Alertas y reglas |
| Administración | `#/usuarios` | Usuarios |
| | `#/auditoria` | Registro de auditoría |

## Estructura general

```
+----------------+---------------------------------------------------------+
| (o) Aulas IoT  |  ☰  Panel                      Actuar como [Ana Pérez ▾] |
|  Monitoreo     +---------------------------------------------------------+
|                |                                                         |
| ▦ Panel        |                    área de contenido                    |
|                |                                                         |
| INFRAESTRUCT.  |                                                         |
| 🏢 Edificios   |                                                         |
| 🚪 Aulas       |                                                         |
| 📡 Dispositivos|                                                         |
|                |                                                         |
| OPERACIÓN      |                                                         |
| 🗓 Horarios     |                                                         |
| 🛠 Mantenim.    |                                                         |
| ⚡ Comandos     |                                                         |
| 🔔 Alertas     |                                                         |
|                |                                                         |
| ADMINISTRACIÓN |                                                         |
| 👥 Usuarios    |                                                         |
| 📋 Auditoría   |                                                         |
|                |                                                         |
| UAM · Serv.Web |                                                         |
+----------------+---------------------------------------------------------+
```

En pantallas estrechas el menú lateral se oculta y se abre con el botón ☰.

## Panel (`#/panel`)

Fuente: `GET /api/dashboard` y `GET /api/alerts?open=true&size=5`. Cada indicador enlaza a su pantalla.

```
+-----------+ +-----------+ +---------------+ +------------------+
| Edificios | | Aulas     | | Dispositivos  | | Usuarios activos |
|     3     | |    12     | |      28       | |        9         |
|           | |           | |  2 sin señal  | |                  |
+-----------+ +-----------+ +---------------+ +------------------+
+-----------------+ +--------------------+ +-----------------+ +----------------------+
| Alertas abiertas| | Mantenim. abierto  | | Comandos pend.  | | Disp. sin señal      |
|       4         | |         2          | |       1         | |         2            |
| Requieren aten. | | Abiertas o en curso| | Pend. o enviados| | En línea, 15+ min    |
+-----------------+ +--------------------+ +-----------------+ +----------------------+
+----------------------------------+ +-------------------------------------------+
| Dispositivos por estado          | | Alertas abiertas recientes                |
| [██████████████░░░░░▒▒]          | | [ALTA]  Temperatura alta                  |
| ● En línea 24  ○ Sin conexión 2  | |   Sensor A-101 · valor 35 · hace 5 min    |
| ● Mantenim. 1  ● Retirado 1      | | [MEDIA] Humedad baja                      |
|                                  | |   Sensor B-204 · valor 18 · hace 1 h      |
+----------------------------------+ +-------------------------------------------+
```

Las tarjetas de alertas y de dispositivos sin señal cambian de color (`alert` / `ok`) según haya o no
elementos que requieran atención.

## Dispositivos (`#/dispositivos`)

Listado filtrable por aula (`GET /api/devices?classroomId=`) con estado, tipo y última señal.
Cada fila abre el **detalle** (`#/dispositivos/<id>`): último valor por métrica, gráfico de línea
de la métrica elegida, cambio de estado y registro de una lectura manual.

```
Dispositivos                                       [Aula: Todas ▾]  [+ Nuevo]
+-------------------------------------------------------------------------+
| Nombre        | Aula  | Tipo     | Estado       | Última señal | Acción   |
|---------------+-------+----------+--------------+--------------+----------|
| Sensor A-101  | A-101 | Sensor   | [En línea]   | hace 2 min   | [Detalle]|
| Clima A-101   | A-101 | Actuador | [En línea]   | hace 3 min   | [Detalle]|
| Sensor B-204  | B-204 | Sensor   | [Sin conex.] | hace 2 h     | [Detalle]|
+-------------------------------------------------------------------------+
                                                       « 1 2 3 »
```

## Alertas y reglas (`#/alertas`)

Dos pestañas: **Alertas** (con filtro "Solo abiertas") y **Reglas** (umbral por métrica).
Las alertas se generan al ingresar una lectura que supera una regla y no se duplican mientras
haya una abierta para la misma regla y dispositivo.

```
[ Alertas ]  Reglas
Alertas                                                   [x] Solo abiertas
+--------------------------------------------------------------------------+
| Severidad | Alerta                  | Dispositivo | Disparada | Estado   |
|-----------+-------------------------+-------------+-----------+----------|
| [ALTA]    | Temperatura alta        | Sensor A-101| 07/12 9:40| [Abierta]|
|           | temperature > 30 · 35   |             |           |          |
|           |                         |             | [Reconocer] [Resolver] |
| [MEDIA]   | Humedad baja            | Sensor B-204| 07/12 8:05| [Reconocida por Ana] |
|           | humidity < 20 · 18      |             |           | [Resolver]           |
+--------------------------------------------------------------------------+
```

Reconocer y resolver requieren tener un usuario elegido en "Actuar como"; si no, se muestra un aviso.

## Formularios (modal)

Altas y ediciones usan un modal. Los errores de validación (400) se muestran bajo cada campo; las
reglas de negocio (409/422) se muestran como aviso con el mensaje en español.

```
+--------------------------------------------------+
|  Nuevo horario                               [x] |
|--------------------------------------------------|
|  Aula        [ A-101              ▾ ]            |
|  Docente     [ Luis Mora          ▾ ]            |
|  Día         [ Lunes              ▾ ]            |
|  Inicio      [ 08:00 ]   Fin  [ 10:00 ]          |
|                                                  |
|  ⚠ El horario se solapa con otro del aula.       |
|                                                  |
|                       [Cancelar]  [Guardar]      |
+--------------------------------------------------+
```

## Resto de pantallas

| Pantalla | Contenido | Acciones |
|---|---|---|
| Edificios | Nombre, dirección y fecha de creación | Alta; enlace a sus aulas |
| Aulas | Código, edificio, piso, capacidad y estado | Alta; enlace a dispositivos |
| Horarios | Franjas por aula y docente (solo usuarios TEACHER activos) | Alta, eliminar; rechaza solapes |
| Mantenimiento | Solicitudes con prioridad, estado y técnico (solo TECHNICIAN activos) | Crear, asignar técnico, avanzar estado |
| Comandos | Comandos a actuadores (payload JSON): pendiente → enviado → confirmado, o fallido | Crear, marcar enviado, confirmar, marcar fallido |
| Usuarios | Nombre, correo, rol y estado; la contraseña nunca se muestra | Alta, activar/desactivar |
| Auditoría | Registro de acciones con usuario, entidad y fecha, paginado | Solo lectura |

## Decisiones de diseño y alternativas

| Decisión | Alternativa descartada | Motivo |
|---|---|---|
| Archivos estáticos sin build | SPA con framework y bundler | Entregable pequeño; evita Node y un segundo pipeline. |
| Rutas por hash | History API | No requiere que el servidor devuelva `index.html` para cada ruta. |
| "Actuar como" | Login con JWT | La autenticación está en la hoja de ruta; así se prueban las reglas por rol ya. |
| Modal para formularios | Página de edición por entidad | Menos rutas y el usuario conserva el contexto de la tabla. |

# Dashboard e historial del cliente — B10 / HU-11

## Alcance disponible

Las pantallas 05 (dashboard del cliente) y 09 (mis reservas e historial), más el detalle propio, muestran datos reales de MySQL filtrados por la identidad de la sesión. No crean, modifican ni cancelan reservas.

| Ruta | Vista | Contenido |
|---|---|---|
| `GET /cliente` | `cliente/dashboard` | Saludo, próxima reserva activa o estado vacío y accesos a Buscar mesa (`/disponibilidad`), Mis reservas y Mi perfil. |
| `GET /cliente/reservas` | `cliente/historial` | Todas las reservas propias, con código, fecha, hora de inicio y fin, mesa, personas, estado y enlace al detalle. Incluye estado vacío. |
| `GET /cliente/reservas/{id}/detalle` | `cliente/detalle` | Detalle de una reserva propia, incluida la fecha de registro. |
| `GET /cliente/reservas/{id}` | JSON (existente) | Se conserva sin cambios en `PortalController`. |

La referencia visual es el PDF corregido de Fase 5, §7.05 y §7.09. En móvil, la tabla del historial pasa a tarjetas usando la clase `.tabla` existente. Los estilos propios están en `static/css/cliente.css`; no se modificaron `la-mesa.css` ni `fragments/iam.html`. La fidelidad con Figma la verifica Daniela; este documento no afirma acceso a Figma.

No se enlazan rutas que aún no existen: modificar y cancelar (B11), notificaciones 05B (B12) y comprobante/QR (B13) se agregarán en sus tareas.

## Seguridad y consulta

- `IamConfig` ya exige `ROLE_CLIENTE` y `GESTIONAR_RESERVAS_PROPIAS` en `/cliente/**`, también para `/cliente`. `ConsultaReservaService` repite esa condición con `@PreAuthorize`.
- El id del cliente se obtiene siempre de `AuthService.identidad()`; los parámetros de la petición, como `idCliente`, se ignoran.
- Una reserva ajena o inexistente responde 404 sin revelar datos. Un id fuera del rango INT positivo responde 400.
- La consulta parte de `v_historial_cliente` y la complementa con un JOIN parametrizado a `reservas` por `codigo_unico` e `id_cliente`, para obtener `id_reserva`, `hora_fin` y `fecha_creacion`, que la vista no expone. El SQL original no se modificó.
- Orden del historial: `fecha DESC, hora_inicio DESC, id_reserva DESC`.
- Próxima reserva: la PENDIENTE o CONFIRMADA más cercana cuya hora de fin aún no ha pasado. Una reserva en curso hoy cuenta como próxima. El momento actual sale del `Clock` de America/Bogota.
- Lectura en transacción `readOnly` con propagación REQUIRED. Un error de base de datos responde 503 genérico mediante `ErroresAdvice`.
- B10 solo expone GET; no hay formularios que requieran CSRF.

## Desviación temporal del contrato

El contrato define `ConsultaReservaService.detallePropio(long) : ReservaResumen`. `ReservaResumen` pertenece a B03 (Andrés) y aún no está integrado en dev, por lo que no se copió ni se creó un stub. Mientras tanto, `detallePropio` devuelve `Optional<HistorialReservaItem>`, cuyos campos son un subconjunto de `ReservaResumen`. Cuando B03 se integre se coordinará el ajuste de la firma. El estado se guarda como `String` con el valor del ENUM SQL; no se creó `EstadoReserva`.

`detalleRecepcion` y `/recepcion/reservas/{id}/detalle` corresponden al panel de recepción (B07) y no forman parte de este incremento.

## Cambio coordinado en PortalController

Se retiró `/cliente` del mapeo compartido del portal provisional: `@GetMapping({"/recepcion","/admin"})`. `/panel`, `/mi-perfil`, la administración y el JSON `GET /cliente/reservas/{id}` no cambian. La matriz asigna este cambio a B10; se informa a Luis (coordinación) y a Andrés (B07/B09) en el PR.

## Pruebas

`HistorialReservasMysqlTest` (MySQL de integración 3326, mediante `scripts/probar.ps1`) cubre:

- historial propio con los cuatro estados y código generado por el trigger;
- aislamiento entre clientes;
- orden;
- estados vacíos;
- parámetro `idCliente` ignorado;
- detalle propio, ajeno o inexistente (404) e id inválido (400);
- próxima reserva, excluyendo canceladas, finalizadas, pasadas y las de hoy ya terminadas;
- dashboard sin enlaces a rutas inexistentes;
- regresión del JSON existente y del portal de recepción y administración;
- acceso anónimo, de personal y de cliente sin permiso;
- autorización del servicio llamado directamente;
- 503 seguro;
- transacción de solo lectura;
- flujo T2 con login real hasta el detalle.

Las fixtures se crean y revierten dentro de la transacción de cada prueba.

Resultado del 09/12/2026 en la rama `hu-11_historial-reservas` (Windows 11, JDK 25, MySQL 8.4 de integración en 3326): 141 pruebas, 0 fallos, 0 errores y 0 omitidas (118 previas más 23 de B10).

## Verificación responsive

Se usó el backend IT en 18082, Playwright 1.62.1 instalado fuera de Git y Chrome. Se revisaron dashboard, historial y detalle con datos reales de `ana.torres@correo.test`, y los estados vacíos con un cliente recién registrado, en 320, 390, 480, 768, 1024 y 1440 px: 30 vistas, 0 fallos.

Criterios comprobados:

- sin desbordamiento horizontal;
- enlaces y botones visibles con al menos 48 px de alto;
- un solo `h1`;
- enlace de salto alcanzable con teclado y contorno de foco visible;
- detalle inexistente responde 404;
- sin errores de JavaScript.

Las capturas son evidencia local y no se versionan. Límites: no es una auditoría completa de accesibilidad ni de lector de pantalla. Los datos de demostración no incluyen un cliente con los cuatro estados, así que el estilo visual de Cancelada y Finalizada se cubre en las pruebas HTML (texto renderizado), no en las capturas.

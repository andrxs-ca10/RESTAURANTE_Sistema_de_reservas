# Validación responsive, accesibilidad y comparación con Figma — B15 / HU-11

Revisión posterior al PR #22: [aceptación visual y accesible](aceptacion-visual-final.md). H-01 y H-05 ya están corregidos; también navegación, fuentes/tokens, portal y controles de recepción. La tabla inferior se conserva como evidencia histórica de su autora, con sus fechas y límites; sus propuestas pendientes se actualizan en el informe nuevo, sin atribuir aprobación ajena.

## 1. Alcance, entorno y límites

| Dato | Valor |
|---|---|
| Rama / base | `hu-11_validacion-responsive` desde dev `74b825d` (incluye B01, B10 y B02). |
| Fecha | 09/12/2026 (America/Bogota). |
| Entorno | Windows 11, JDK 25, MySQL 8.4 de integración (3326), backend IT en 18082 (`scripts/iniciar-app.ps1 -Pruebas`), Chrome estable y Playwright 1.62.1 como herramienta externa fuera de Git. |
| Anchos | 320, 390, 480, 768, 1024 y 1440 px (alto 1000 px). |
| Cobertura | 15 pantallas en 25 estados × 6 anchos = **150 mediciones**, 1 609 pasos de teclado y 13 interacciones funcionales. |
| Regresión | `scripts/probar.ps1`: 154 pruebas, 0 fallos y 0 omitidas, tras las correcciones. |
| Referencia visual | Figma de Fase 5, consultado en solo lectura, y PDF corregido de Fase 5 como complemento. |

**Límites:**
- Esto **no es una certificación WCAG**. Las comprobaciones son automatizadas y se complementan con revisión visual de capturas.
- No se probó con un lector de pantalla real ni con usuarios, ni se probó zoom del navegador por encima de lo que cubren los anchos de 320–480 px (reflujo).
- El contraste se calcula sobre colores CSS computados. Se excluyen imágenes y degradados; en esta ejecución no hubo exclusiones.
- Figma no tiene marcos de tablet, así que 768 y 1024 se contrastan con el PDF (§7.xx.1).
- **El conector de Figma alcanzó el límite de llamadas del plan Starter durante la revisión.** Solo se compararon visualmente los marcos 05 (escritorio y móvil), 09, 07 y 07B (escritorio), además de los tokens del encabezado. El resto queda pendiente de verificación visual por Daniela (ver F-09).

## 2. Método

El guion propio (fuera de Git) aplica en cada pantalla, estado y ancho:

| Criterio | Regla aplicada |
|---|---|
| Overflow horizontal | `scrollWidth ≤ innerWidth + 1`. |
| Objetivos táctiles | Botones, campos, `summary` y enlaces fuera de un texto corrido: alto ≥ 47,5 px y ancho ≥ 24 px. Los enlaces dentro de un párrafo se informan aparte; no hubo ninguno. |
| Foco y orden | Recorrido completo con Tab desde el inicio del documento: el primer elemento es «Saltar al contenido», sin `tabindex` positivo, con contorno o sombra visible en cada elemento y sin saltos visuales hacia atrás (excluida la vuelta al inicio). |
| Etiquetas y errores | Nombre accesible en todo campo. En los estados de error: `aria-invalid="true"`, `aria-describedby` hacia ids existentes con texto, y un resumen con `role="alert"` o `status`. |
| Contraste | 4,5:1 para texto normal y 3:1 para texto grande (≥ 24 px, o ≥ 18,66 px en negrita) sobre el fondo efectivo; 3:1 para los bordes de los campos. Autocomprobación del cálculo: #777 sobre blanco = 4,48 y negro sobre blanco = 21. |
| Espaciado de texto (1.4.12) | Se aplica `line-height` 1,5, `letter-spacing` 0,12 em, `word-spacing` 0,16 em y párrafos de 2 em, y se buscan desbordes y recortes nuevos. |
| Tablas en móvil | En ≤ 550 px, las filas como tarjetas y cada celda con `data-label`. |
| Estructura | `lang="es"`, un solo `h1`, título de página y sin errores de JavaScript. |

Los estados de error de registro y nueva contraseña se provocaron desactivando la validación del navegador (`noValidate`), como ocurriría sin JavaScript. Así se ven los mensajes del servidor. La recuperación usó el buzón local privado; no se imprimieron ni se capturaron códigos ni contraseñas.

## 3. Matriz pantalla × ancho

Leyenda: **OK** = cumple todos los criterios de §2. **OK\*** = cumple, con nota. La evidencia es la captura local `<estado>-<ancho>.png` (fuera de Git) y `resultados.json` del guion.

| # | Pantalla / estado | Propietario | 320 | 390 | 480 | 768 | 1024 | 1440 | Notas |
|---|---|---|---|---|---|---|---|---|---|
| 1 | Inicio | Luis | OK | OK | OK | OK | OK | OK | — |
| 2 | Login | Luis | OK | OK | OK | OK | OK | OK | — |
| 2b | Login con error | Luis | OK | OK | OK | OK | OK | OK | `role="alert"`. |
| 3 | Registro | Luis | OK | OK | OK | OK | OK | OK | Checklist y «Mostrar» funcionan. |
| 3b | Registro con errores del servidor | Luis | OK\* | OK\* | OK\* | OK\* | OK\* | OK\* | H-01. |
| 4 | Confirmación de registro (`/login?registro`) | Luis | OK | OK | OK | OK | OK | OK | `role="status"`. Ver F-07. |
| 5 | Recuperar: correo | Luis | OK | OK | OK | OK | OK | OK | — |
| 6 | Recuperar: código | Luis | OK | OK | OK | OK | OK | OK | — |
| 6b | Recuperar: código incorrecto | Luis | OK | OK | OK | OK | OK | OK | `role="alert"`. |
| 7 | Recuperar: nueva contraseña | Luis | OK | OK | OK | OK | OK | OK | — |
| 7b | Nueva contraseña con error del servidor | Luis | OK\* | OK\* | OK\* | OK\* | OK\* | OK\* | H-01. |
| 8 | Contraseña actualizada | Luis | OK | OK | OK | OK | OK | OK | — |
| 9 | Perfil | Luis | OK | OK | OK | OK | OK | OK | — |
| 9b | Perfil con correo duplicado | Luis | OK | OK | OK | OK | OK | OK | Error asociado al campo. |
| 9c | Perfil guardado | Luis | OK | OK | OK | OK | OK | OK | `role="status"`. |
| 10 | Disponibilidad 06 | Luis | OK\* | OK\* | OK\* | OK\* | OK\* | OK\* | H-03. Contador verificado. |
| 10b | Disponibilidad 06 con errores | Luis | OK\* | OK\* | OK\* | OK\* | OK\* | OK\* | H-03. Tres campos con error asociado. |
| 11 | Resultados 07 (lista) | Daniela | OK | OK | OK | OK | OK | OK | Corregido H-04. |
| 12 | Plano 07B con selección | Daniela | OK | OK | OK | OK | OK | OK | Corregido H-04. Ver H-05. |
| 11b | Resultados vacío (V11) | Daniela | OK\* | OK\* | OK\* | OK\* | OK\* | OK\* | H-03 (formulario «Cambiar búsqueda» abierto). |
| 13 | Panel del cliente 05 con próxima reserva | Daniela | OK | OK | OK | OK | OK | OK | Corregido F-05. |
| 13b | Panel del cliente 05 vacío | Daniela | OK | OK | OK | OK | OK | OK | — |
| 14 | Historial 09 con datos | Daniela | OK | OK | OK | OK | OK | OK | Tarjetas en ≤ 550 px. Corregido F-05. |
| 14b | Historial 09 vacío | Daniela | OK | OK | OK | OK | OK | OK | — |
| 15 | Detalle de reserva | Daniela | OK | OK | OK | OK | OK | OK | Ver F-06. |

Resultado agregado: 0 casos de overflow, 0 objetivos menores de 48 px, 0 campos sin nombre, 0 fallos de contraste de texto o de borde, 0 errores sin asociar, 0 recortes con espaciado de texto y 0 errores de JavaScript. Las 13 interacciones funcionales pasaron: checklist y «Mostrar» del registro; correo local de recuperación; errores de servidor del registro y de nueva contraseña; contador de 06; Espacio y flechas en 07; `aria-pressed` y conservación de la selección en 07B; «Cambiar búsqueda»; y foco en la primera y segunda subparte de la fecha en 06 y 07.

## 4. Hallazgos

Severidad: **Alta** si bloquea el uso o la accesibilidad. **Media** si lo degrada. **Baja** para diferencias visuales o de diseño. **Info** si no hay brecha.

| ID | Pantalla | Anchos | Criterio | Evidencia | Brecha | Sev. | Responsable | Acción propuesta / estado |
|---|---|---|---|---|---|---|---|---|
| H-01 | Registro y nueva contraseña (errores del servidor) | Todos | Errores asociados | `registro-errores-*`, `recuperar-nueva-error-*`. `aria-invalid` solo en nombre, teléfono y correo. | `#contrasena` y `#confirmacion` no reciben `aria-invalid="true"` cuando el servidor rechaza la clave, aunque sí tienen `aria-describedby`. | Media | Luis (`auth/registro.html`, `auth/nueva.html`) | Propuesta: añadir `th:attr="aria-invalid=..."` como en los demás campos. **Pendiente de coordinar.** |
| H-02 | Pantallas de acceso con panel lateral | 1024, 1440 | Espaciado de texto | `.lateral` tiene `overflow:hidden` | El recorte ya existe sin el espaciado y corresponde al círculo decorativo `:after`; no se pierde texto. | Info | Luis | Sin acción. |
| H-03 | 06, 06 con errores, 07 vacío | Todos | Foco visible | El recorrido automático marcó fecha y horas, pero las capturas `foco-fecha-06/07-390.png` y `…-segmento2-…` muestran contorno de 3 px y `:focus-visible` en la primera y la segunda subparte. | Falso positivo de la medición sobre las subpartes de `input[type=date/time]` en Chrome. | Info | — | Sin acción. Verificado manualmente. |
| H-04 | 07B (tarjetas del plano) | 480 | Espaciado de texto | `resultados-plano-480` (ejecución inicial) | `.mesa-opcion{overflow:hidden}` recortaba «Seleccionar mesa» al ampliar el espaciado. | Media | Daniela | **Corregido**: sin `overflow:hidden`; el redondeo pasa a `.mesa-dibujo` y el botón visual puede partir línea. |
| H-05 | 07/07B | < 1024 | Uso en móvil | `resultados-plano-390` | El panel «Mesa seleccionada» queda después de la lista. La tarjeta muestra «Seleccionada», pero el resumen no queda a la vista. | Baja | Daniela | Pendiente: decidir con M07B de Figma (no consultado por el límite) si se usa una barra fija inferior. |
| H-06 | Historial de la cuenta de demostración | — | Datos de evidencia | `cliente-historial-*` | La base de integración acumula reservas pendientes de mesas «Integración aislada» de ejecuciones anteriores. En este turno no se identificó qué suite las deja. | Info | Equipo (B17) | Revisar qué prueba no revierte sus datos antes de generar evidencias finales. |

## 5. Comparación con Figma

**Tokens confirmados en el encabezado de 05** (nodo «Encabezado», contexto de diseño de Figma):

| Elemento | Figma | Implementado (`la-mesa.css`) |
|---|---|---|
| Títulos y marca | Space Grotesk Bold | Arial |
| Texto e interfaz | Inter (Regular, Medium, Semi Bold) | Arial |
| Vino | `#7a1f2b` | `#7d1d2c` |
| Tinta | `#1f1a17` | `#231e1a` |
| Texto secundario | `#5e5650` / `#4a433d` | `#625c56` |
| Borde | `#e3ddd6` / `#cfc7be` | `#d6d0c8` / `#e3ddd6` |
| Píldora activa | `#f4e6e8` | `#f1e2e4` |
| Error | `#b42318` | `#b11d27` |
| Botones del encabezado | 40–44 px de alto | 48 px (la app cumple el objetivo táctil del proyecto) |

| ID | Pantalla | Diferencia frente a Figma | Sev. | Responsable | Acción |
|---|---|---|---|---|---|
| F-01 | Todas | Tipografía Arial frente a Space Grotesk + Inter. | Baja | Luis (`la-mesa.css`), coordinación visual B15 | Propuesta: alojar las fuentes en `static/` (licencia OFL). La CSP actual (`default-src 'self'`) bloquearía Google Fonts. Validar el contraste y los 48 px tras el cambio. |
| F-02 | Todas | Tokens de color con diferencias pequeñas (tabla anterior). | Baja | Luis (`la-mesa.css`) | Propuesta: alinear las variables de `:root` con los valores de Figma; todos mantienen el contraste. |
| F-03 | Pantallas autenticadas | La navegación de Figma tiene Inicio/Disponibilidad/Mis reservas/Mi perfil, notificaciones, avatar con nombre y rol, y en móvil una barra inferior de pestañas. La app solo tiene «Mi portal» y «Cerrar sesión». | Media | Luis (`fragments/iam.html`), con Andrés para recepción/administración | Propuesta coordinada: enlazar solo rutas existentes. Notificaciones depende de B12. |
| F-04 | 05 | Figma tiene un banner vino con la fecha y «Buscar mesa», un bloque de fecha en la próxima reserva, accesos rápidos en lista con iconos y, en móvil, una nota de horario y anticipación. | Baja | Daniela | Decisión de diseño pendiente (no se rediseña en B15). «Modificar» y «Comprobante» dependen de B11 y B13. |
| F-05 | 05 / 09 | Etiquetas de estado sin el color de Figma (Finalizada en gris), «Ver detalle» como enlace en 09, botón secundario en 05, sin «Nueva reserva» y cabecera de tabla distinta. | Baja | Daniela | **Corregido** (ver §6). |
| F-06 | Detalle | Figma lo presenta como modal sobre 09; la app usa una página `/cliente/reservas/{id}/detalle`. | Baja | Daniela | Se mantiene la página (contrato §6, funciona sin JavaScript y con URL propia). Documentado. |
| F-07 | 03B | Figma tiene una pantalla de confirmación propia; la app muestra un mensaje en el login (`?registro`). | Baja | Luis | Propuesta para coordinar; funcionalmente cumple (`role="status"`). |
| F-08 | 07/07B | El plano de Figma incluye mesas no disponibles y una distribución fija; la app solo muestra las disponibles, agrupadas por ubicación. | Baja | Daniela | Decisión ya documentada en `resultados-seleccion-mesas.md`; mejora coordinada aparte. |
| F-09 | 01, 02, 03, 03B, 04–04D, 06, 11 y móviles M07, M07B, M09, M09 detalle | Sin comparación visual por el límite del conector. | — | Daniela | Verificar en Figma y completar esta tabla; no se infieren diferencias. |

## 6. Correcciones aplicadas (solo archivos de Daniela)

| Archivo | Antes | Después |
|---|---|---|
| `static/css/resultados.css` | `.mesa-opcion` con `overflow:hidden`. | Sin recorte: `.mesa-dibujo` redondea sus esquinas superiores y el texto del botón visual puede partir línea (H-04). |
| `static/css/cliente.css` | Estados con borde: pendiente `#7a4a06`, confirmada y cancelada con `--exito`/`--error`, finalizada gris. | Colores tomados por muestreo de la captura oficial de 09 (pendiente `#6b4500`/`#fff1cc`, confirmada `#1c6336`/`#ddf1e3`, finalizada `#1f4f8a`/`#e3ecf8`, cancelada `#9b1c1c`/`#fbe3e3`) con un punto de color; el texto sigue presente y el contraste se mantiene. |
| `static/css/cliente.css` | Cabecera de tabla en negrita normal; «Ver detalle» como enlace. | Cabecera en mayúsculas de 12 px `#5e5650` sobre `#fbfaf8`; «Ver detalle» como botón con borde de 48 px. |
| `templates/cliente/historial.html` | Sin acceso a una nueva reserva con datos. | Encabezado con «Nueva reserva» hacia la ruta existente `/disponibilidad`, a ancho completo en móvil. |
| `templates/cliente/dashboard.html` | «Ver detalle» como botón secundario. | Botón principal, como en Figma 05. |

Las pruebas `HistorialReservasMysqlTest` (23) y `ResultadosDisponibilidadMysqlTest` (13) siguen en verde sin cambios.

## 7. Evidencias

Las capturas (150 de pantallas y 4 de foco), `resultados.json`, el guion y las capturas de Figma se conservan fuera de Git. Con la aprobación de Daniela (09/12/2026), este conjunto pequeño, sin correos, códigos ni contraseñas, se copió a `docs/evidencias/ui/`:

1. `cliente-panel-390.png`
2. `cliente-historial-390.png` (tabla como tarjetas)
3. `cliente-historial-1440.png`
4. `cliente-detalle-390.png`
5. `resultados-lista-768.png`
6. `resultados-plano-1440.png`
7. `resultados-vacio-320.png`
8. `foco-fecha-07-390.png`

Los datos visibles son ficticios (Ana Torres de demostración y códigos de reserva generados en la base de integración). Se excluyen las pantallas de perfil y recuperación porque muestran el correo de prueba o el flujo de códigos.

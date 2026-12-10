# Aceptación visual y accesible — revisión posterior al PR #22

## Estado vigente tras PR #22–24

Ver [validación definitiva](entrega-validacion-definitiva.md): 365 pruebas sin fallos/errores/omisiones, 37 HTTP, Docker y cuatro contextos verificados; correcciones visuales conservadas, B14 externo documentado y B17 de Laura incorporados. La revisión humana y los límites de accesibilidad/compatibilidad permanecen explícitos. Las notas inferiores describen revisiones anteriores y no sustituyen este estado.


## Alcance y referencias

Base: dev `9223ef9`, actualizada por fast-forward, en la rama de estabilización existente. Main intacta; sin publicación de esta revisión. Luis autoriza corregir exclusivamente diferencias visuales/accesibles comprobadas, reutilizando B15 y las 114 medidas de B17. No se repiten auditorías técnicas ni se modifica B14.

Se consultan el PDF oficial corregido de Fase 5 (fichas 01–17 y detalles Mobile/Tablet 05, 07 y 11, páginas 14–19 y 26–27) y los tokens ya contrastados en `validacion-responsive.md`. Se reutilizan las fichas renderizadas; no se vuelve a extraer ni auditar fases 1–4.

El conector Figma rechaza `create_session` y `get_design_context` por falta de acceso de edición; también rechazó el feedback. La alternativa por navegador **sí permite lectura pública**, sin registro ni edición del diseño. Se inspeccionó y capturó `M07B_Plano_Mesas`, nodo [91:717](https://www.figma.com/design/9tGeDbUiONlMmT0u7ZmVQb/?node-id=91-717), confirmando el resumen fijo sobre la navegación inferior. El resto se contrasta con el PDF y la evidencia B15, sin atribuir una nueva inspección exhaustiva de todas las variantes de Figma ni una aprobación de sus propietarios. Los tokens anteriores conservan su procedencia histórica.

## Correcciones acotadas y autoría

| Hallazgo existente | Archivo / propietario original | Corrección de integración autorizada |
|---|---|---|
| H-01: contraseña y confirmación sin estado accesible de error | `auth/registro.html`, `auth/nueva.html` / Luis | `aria-invalid` según los errores reales `claveValida` y `coinciden`; mensajes y referencias existentes conservados. Verificación focalizada en ambas vistas, sin cambiar credenciales. |
| F-01/F-02: tipografía y tokens distintos | `la-mesa.css`, fuentes locales / compartidos Luis | Inter y Space Grotesk variables locales, con licencias OFL y procedencia/versiones/integridad; vino, tinta, secundario, error y píldora según tokens documentados. No se cambia CSP ni se carga Google Fonts en el navegador. Se conservan los bordes más contrastados de los campos. |
| F-03: navegación autenticada incompleta | `fragments/iam.html`, `NavegacionAdvice` / compartidos Luis | Rutas reales según rol y permisos, navegación inferior del cliente en móvil/tablet, ubicación actual por `aria-current`, accesos de personal y logout POST conservado. El advice solo proporciona la ruta para presentación; no cambia autorización. |
| F-04: jerarquía del portal 05 | `cliente/dashboard.html`, `cliente.css` / Daniela | Cabecera vino con búsqueda autorizada, ficha de fecha derivada de la reserva real y panel/accesos en dos columnas cuando hay espacio, apilados en móvil. Se conservan contenido, vacío, acciones y contratos; no se inventan horarios ni fechas de ejemplo. |
| Salto sin foco real, demostrado en navegador | Destinos `main` de las vistas existentes / autores originales conservados | Se añade únicamente `tabindex="-1"` a los 32 destinos que carecían del atributo. Enter en «Saltar al contenido» ahora enfoca MAIN/principal de forma nativa; no depende de JS ni altera el orden de Tab. Se conservan finales de línea para reducir ruido en el diff. |
| Objetivos táctiles pequeños en recepción | `recepcion.css` / Andrés B07 | Las medidas reales encontraron marca de 32 px, chips/detalle de 44 px y campos/botones de 46 px. Se elevan esos mínimos y la navegación lateral a 48 px, incluido «Volver» del detalle, sin cambiar acciones o reglas. |
| H-05: selección lejos del resumen móvil | `resultados.html`, `resultados.js`, `resultados.css` / Daniela B02 | Confirmado en M07B, se incorpora un resumen compacto y Continuar sobre la navegación inferior. El botón pertenece al mismo `form-continuar` GET, conserva radio/criterios, funciona por teclado y no crea reservas. El panel completo se conserva para escritorio/sin JS. Separación y espacio final impiden ocultar controles con ambas barras. |
| Código de reserva hereda formato OTP | `la-mesa.css`, vistas/CSS de recepción / autores originales | `.codigo` general hacía que los códigos de reserva adoptaran 28 px y espaciado de seis dígitos. Se acota a `input.codigo`: reserva vuelve a 20 px compactos y OTP conserva 28 px/maxlength 6. Se reutiliza además el PNG oficial existente en los cuatro puntos de marca de recepción, sin redibujarlo. |
| Fuentes no disponibles sin sesión | `IamConfig`, verificación de vistas IAM / Luis | Se permite únicamente `/fonts/**` junto a CSS/JS/imágenes estáticas. Las fuentes públicas antes redirigían al login. Un test sin sesión verifica 200 y firma WOFF2; las guardias de negocio, roles, CSRF y CSP se conservan. |

Se preservan autorías e historia; la autorización de Luis no equivale a revisión o conformidad de los demás integrantes. No se modifican servicios de reservas, reglas RBAC, SQL ni proveedor SMTP. El único ajuste del filtro IAM permite fuentes estáticas públicas; no amplía rutas de negocio ni crea navegación hacia rutas inexistentes.

## Criterios y validación focalizada

Prioridades: rutas y permisos visibles, teclado/foco, errores asociados, contraste, 48 px y adaptación de los cambios a seis anchos. Las 364 pruebas y 37 HTTP anteriores se conservan como evidencia histórica; no se presenta una regresión completa nueva de esta revisión.

- Primera focalizada: **40 aprobadas, 0 fallidas, 0 errores y 0 omitidas** (25 historial, 13 resultados y 2 casos IAM de vistas/errores). Incluye una prueba nueva de navegación actual/permisos y refuerza el test de errores en registro/nueva contraseña, sin eliminar las validaciones previas.
- Tras el salto nativo: **4 aprobadas, sin fallos/errores/omisiones**. Una invocación intermedia omitió dos casos por faltar `LA_MESA_DB_RULES`; se excluyó como evidencia y se repitió correctamente. No se modificaron ni deshabilitaron las condiciones de aislamiento.
- Tras el resumen móvil: **13 aprobadas, sin fallos/errores/omisiones**. Se comprobó además por navegador que Enter en el Continuar compacto lleva a B03 con la misma mesa, fecha, horas y personas, sin confirmar una reserva.
- Cierre de fuentes públicas: **1 aprobada, sin fallos/errores/omisiones**, con recursos WOFF2 solicitados sin sesión. Se repiten solo las medidas públicas afectadas; ambas fuentes se confirman cargadas antes de autenticar.
- Las ejecuciones se solapan y **no se suman como casos únicos**, ni equivalen a una regresión completa. Todas usan exclusivamente el MySQL IT existente. No se ejecutan las carreras HTTP ni auditorías técnicas ya aprobadas por esta corrección de presentación.

### Medidas y teclado

**132 medidas válidas: 22 estados × seis anchos** (320/390/480/768/1024/1440), cubriendo las 17 principales, plano, bandeja, comprobante, detalle de recepción y campo OTP. Las medidas no afectadas por los ajustes sucesivos se reutilizan; solo resultados/plano y recepción/detalle se repitieron tras sus correcciones. Las medidas iniciales fallidas de recepción se conservan aparte y no se cuentan como aprobadas.

Resultado: cero desbordamientos, cero contrastes inferiores a 4,5:1 de texto normal o 3:1 grande, cero bordes de campos bajo 3:1 y cero controles bajo el objetivo de 48 px en las comprobaciones aplicables. Contraste calculado con colores computados y composición alfa; no certifica imágenes/degradados. Se inspeccionaron visualmente portal y recepción móviles y M07B oficial; fuentes Inter/Space Grotesk efectivamente cargadas. No hubo errores de consola capturados.

Trece controles del portal recorren Tab con foco visible y sin ocultarse tras la barra; se sale del documento después del último, sin trampa de teclado. Se verifican Inicio/Mis reservas/Mi perfil y la continuación del plano con Enter, radio con Espacio, selector Lista/Plano y foco de los saltos. Las barras del resumen y navegación no se superponen. Los mensajes de contraseña se verifican en las vistas renderizadas con `aria-invalid` y referencias a sus errores. El campo OTP se inspeccionó vacío mediante un correo ficticio no registrado, sin cambiar contraseñas ni acreditar envío.

Activos: WOFF2 locales de Inter y Space Grotesk, Fontsource Variable 5.3.1, aproximadamente 70 KB combinados, con licencias OFL y hashes de procedencia en `static/fonts/fuentes-origen.json`. El logo existente no cambia sus bytes; se reutiliza en sus huecos, cargado y con geometría 32×32 en recepción. La CSP se conserva, sin fuentes remotas ni nuevas dependencias Maven.

Los controles de 48 px se conservan aunque algunos originales de Figma midan 40–44 px. Detalle propio con URL y confirmación nativa de cancelación se conservan conforme al contrato; no se sustituyen por modales dependientes de JavaScript. El plano sigue mostrando disponibilidad real agrupada, no mesas de muestra.

## Pendientes de aceptación

H-01 y H-05 quedan corregidos y verificados localmente. Navegación, fuentes/tokens principales, jerarquía del portal, objetivos táctiles y lectura de códigos quedan corregidos en el alcance comprobado. El PDF y M07B público permiten avanzar pese a la limitación del conector; no se afirma coincidencia píxel a píxel con todos los marcos ni todas las variantes.

Se conservan diferencias deliberadas: controles de 48 px, página propia de detalle, confirmación de registro en login con `role=status`, confirmación nativa de cancelación y plano basado solo en disponibilidad real. Su aceptación visual final corresponde a revisión humana; no se introducen modales, datos de muestra o funcionalidades nuevas para copiar una captura. Sigue pendiente la inspección con lector de pantalla real y otros motores de navegador; no se declara certificación WCAG. B14 continúa con Laura, fuera del alcance. No hay commit ni publicación de esta revisión, ni cambios de main o datos operativos.

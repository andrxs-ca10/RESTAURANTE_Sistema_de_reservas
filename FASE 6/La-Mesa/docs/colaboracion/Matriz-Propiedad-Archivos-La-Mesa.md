# Matriz de propiedad de componentes y archivos — La Mesa

7 de diciembre de 2026. Documentación común; componentes futuros sujetos a conformidad técnica del equipo. Las rutas son relativas a FASE 6/La-Mesa salvo indicación de raíz Git. No crea archivos Java ni permisos GitHub/CODEOWNERS. [Contratos](Contratos-Tecnicos-La-Mesa.md) y [guía](Guia-Trabajo-Colaborativo-La-Mesa.md) completan esta matriz.

## 1. Responsabilidades y reconocimiento

| Responsable | Tareas asignadas |
|---|---|
| luisbuitrago-hub | B01, B04, B05 y B17 |
| andrxs-ca10 | B03, B06, B07, B08, B09, B16 y B17 |
| daniela0405-laura | B02, B10, B11, B12, B13, B14, B15 y B17 |

Luis desarrolló la línea base, incluidas arquitectura, Docker/infraestructura, IAM/RBAC, autenticación/registro/recuperación/perfil, interfaces públicas, pruebas y publicación, según aclaración que se mantiene como contexto. HU-01/HU-09/HU-10 completas son trabajo previo, no tareas por reasignar. No se inventan aportes concretos anteriores de los otros integrantes. Tampoco se presume su ausencia de aportaciones a fases anteriores. No modificar author/committer ni historial.

Cada integrante implementa, prueba, documenta y corrige sus funcionalidades. Luis coordina contratos e integración; las revisiones se distribuyen entre los tres.

## 2. Archivos existentes: conservar y coordinar

| Existente / patrón | Coordinación o responsable del cambio futuro | Regla |
|---|---|---|
| src/main/java/com/lamesa/controller/PortalController.java | Luis coordina; Daniela cambia ingreso cliente B10; Andrés ingreso recepción/admin B07/B09 | Cambio pequeño acordado por ruta, sin edición simultánea ni mapping duplicado. Preservar perfil y JSON propio existente. |
| security/IamConfig.java, security/VigenciaSesionFilter.java, security/UsuariosDetailsService.java, security/UsuarioAutenticado.java, security/SeguridadConfig.java | Luis coordina seguridad; implementador propone ajuste identificado | No IAM alternativo; matchers exactos y regresión positiva/negativa. Coordinación vigente documentada evita pedir el mismo permiso otra vez. |
| service/AuthService.java y repository/UsuarioRepository.java | Luis como base de identidad; cambios solo coordinados | No insertar lógica de reservas/búsqueda operativa dentro del login para eludir propiedad. |
| dto/RegistroForm.java, dto/PerfilForm.java, dto/ClaveForm.java y validation/PoliticaContrasena.java | Luis, funciones ya verificadas | No adaptar estos DTO a una reserva ni reabrir HU completas. |
| controller/AuthController.java y templates/auth/* | Luis base IAM; Daniela solo coordinación visual/canal acordada | No cambiar comportamiento de autenticación/registro/recuperación sin brecha y aprobación de alcance. |
| service/PermisosService.java, service/AuditService.java y templates/admin/* | Andrés B09, con revisión técnica de Luis | Completar aceptación UI/consulta sin duplicar motor RBAC ni contexto transaccional. |
| service/CorreoRecuperacionService.java, config/CorreoConfig.java, application-mysql.properties | Daniela B14, punto de canal identificado con Luis | Configuración privada y pruebas externas; conservar recuperación local y sus identificadores/tablas. |
| config/TiempoConfig.java y Clock | Luis B05 | Reutilizar zona/reloj; no System.currentTimeMillis disperso para reglas ni calendarios UTC mezclados. |
| exception/ErroresAdvice.java | Luis B04 coordina; implementar handler específico si evita alterar baseline | No mostrar SQLException ni convertir toda regla de reserva en503. |
| src/main/resources/static/css/la-mesa.css | Daniela coordina visual B15; cada autor aporta UI de su módulo | Acordar bloques compartidos antes de editar; no rebrand ni framework nuevo. |
| templates/fragments/iam.html | Daniela coordina navegación/fragmentos | Preservar enlaces, CSRF, accesibilidad y controles existentes. |
| static/js/iam.js | Base existente; Luis técnico/Daniela visual coordinan | No reemplazar por lógica de reservas; separar JS del módulo nuevo cuando corresponda. |
| database/original/* y reference/*; FASE1–5 de raíz | Conservación obligatoria; Luis coordina comprobación | No se adjudica nueva autoría de fuentes académicas ni se cambian originales para adaptar un DTO. |
| database/migrations/V001__recuperacion_acceso.sql | Existente, conservar | No editar una migración ya aplicada como método de desplegar otra versión. |
| database/migrations/* futuros | Autor de la tarea propone; Luis coordina revisión/numeración | Adición no destructiva y solo por necesidad; aplicada en IT y documentada. No ejecutar en datos de otro miembro. |
| database/docker/90-usuario-app.sh y contrato-esquema.properties | Luis coordina; autor de cambio necesita justificación | Privilegios mínimos; no dar root/TRIGGER a Java por comodidad. |
| pom.xml, .mvn/*, mvnw, mvnw.cmd | Luis coordina plataforma; autor justifica cambio | Versiones actuales y Wrapper; no dependencias nuevas sin aprobación ni cambios silenciosos de Java/Boot. |
| Dockerfile, .dockerignore, compose.yaml, compose.pruebas.yaml | Luis coordina arquitectura; Andrés B16 propone ajustes medidos | No eliminar volúmenes, hardcodear secretos o variar nombres del entorno ajeno. Andrés conserva la responsabilidad de implementar B16. |
| scripts/* | Propietario de la necesidad + coordinación técnica Luis | No inventar scripts en guías ni modificar los de pruebas para ocultar un fallo. |
| docs/*, README.md y documentación general futura | Daniela coordina B17; cada autor documenta lo suyo; Andrés evidencia backend | Actualizar estados con fechas, conservar histórico y no publicar resultados no ejecutados. |
| .env | Solo el integrante dueño de ese entorno | Nunca versionar, adjuntar al PR o pedirlo en chat. .env.example conserva marcadores. |
| AGENTS.md de raíz | Instrucciones comunes; cambios coordinados por el equipo | Su incorporación documental no declara conformidad ajena con contratos ni autoriza modificaciones fuera del alcance de la tarea. |

Las abreviaturas security/,dto/,service/,repository/,config/,exception/ son subrutas de src/main/java/com/lamesa/. contrato-esquema.properties está en src/main/resources/database/. Los nombres abreviados se aclaran para que no se creen archivos en un paquete diferente.

## 3. Archivos propuestos: no existen todavía

| Rutas/componentes futuros | Implementador | Consumidores / coordinación |
|---|---|---|
| controller/DisponibilidadController.java, service/DisponibilidadService.java, repository/DisponibilidadRepository.java | Luis B01 | Daniela B02 consume modelo de resultados; Andrés B03 consume intervalo/selección. |
| dto/ConsultaDisponibilidadForm.java, dto/IntervaloReserva.java, dto/MesaDisponible.java | Luis B01/B05 | Acordar firmas primero, publicar mínimo compilable en PR propio antes de consumidores; no versiones duplicadas del DTO. |
| service/SincronizacionMesasService.java y configuración de disparo | Luis B05 | Andrés mesa/panel y pruebas de horario; usar procedimiento, no motor nuevo. |
| controller/ReservaController.java, service/ReservaService.java, repository/ReservaRepository.java, dto/CrearReservaForm.java, dto/ReservaResumen.java | Andrés B03 | Único núcleo de creación; Daniela consume resultado. Luis revisa contrato/carreras, no implementa todo servicio. |
| controller/MesaController.java, service/MesaService.java, repository/MesaRepository.java, dto/CrearMesaForm.java, dto/EditarMesaForm.java | Andrés B06 | Catálogo real para Luis/selección de Daniela. |
| controller/RecepcionController.java, service/RecepcionService.java, repository/RecepcionRepository.java, dto/FiltroRecepcionForm.java, dto/ReubicarReservaForm.java | Andrés B07 | Gestión general con permiso; coordinar estados/conflictos Luis. |
| controller/BusquedaClienteController.java, service/BusquedaClienteService.java, repository/BusquedaClienteRepository.java, dto/BusquedaClienteForm.java, dto/ClienteResumen.java | Andrés B08 | Datos operativos autorizados, no reemplazar búsqueda interna de login. |
| templates/disponibilidad/formulario.html | Luis B01 | Daniela define referencias visuales; Luis implementa su pantalla. |
| templates/disponibilidad/resultados.html, JS/CSS de07/07B | Daniela B02 | Modelo de DisponibilidadController, no endpoint paralelo que cree reservas. |
| templates/reservas/nueva.html y confirmación08 | Andrés B03 | Datos de selección de Daniela y validación de Luis/SQL. |
| controller/ClienteController.java, service/ConsultaReservaService.java, repository/ConsultaReservaRepository.java, dto/HistorialReservaItem.java | Daniela B10 | Consulta propia para historial/detalle; proyección común ReservaResumen coordinada con Andrés. |
| templates/cliente/dashboard.html, historial.html, detalle.html | Daniela B10 | Reemplazan portal provisional solo cuando integradas; preservar GET JSON existente. |
| controller/GestionReservaController.java, service/GestionReservaService.java, repository/GestionReservaRepository.java, dto/ModificarReservaForm.java | Daniela B11 | No segundo ReservaService; misma fuente de reglas SQL. |
| templates/cliente/editar-reserva.html y confirmación de cancelación | Daniela B11 | Propiedad/estados/CSRF, contrato Luis-Andrés. |
| controller/NotificacionController.java, service/NotificacionReservaService.java, repository/NotificacionRepository.java, service/EntregaNotificacionService.java, dto/NotificacionVista.java | Daniela B12/B14 | Conexión transaccional a creación coordinada con Andrés y revisada por Luis. |
| templates/cliente/notificaciones.html | Daniela B12 | No inventar leído/no leído con estado_envio. |
| controller/ComprobanteController.java, service/ComprobanteService.java, templates/cliente/comprobante.html | Daniela B13 | QR por código real y propietario, ZXing existente. |
| exception/ReservaReglaException.java, exception/RecursoNoEncontradoException.java y manejo específico | Luis B04 | Implementadores usan errores públicos acordados, no mensajes SQL crudos. |
| tests por módulo e integración/concurrencia | Autor de cada funcionalidad; Luis B04 coordina carreras | Sin reemplazar las45 existentes por pruebas más débiles. |
| configuración CI futura, si se aprueba dentro de B17 | Andrés backend; Luis revisa y Daniela documenta | No existe workflow ahora. No instalar checks requeridos ficticios sin validación previa. |

Plantillas propuestas se ajustan a las17pantallas, no a un diseño nuevo. No representan clases creadas o funcionalidades terminadas.

## 4. DTO y repositorios compartidos

Luis coordina contratos; eso no le atribuye la implementación de todo DTO. Andrés publica ReservaResumen y la interfaz mínima necesaria dentro de B03; Daniela publica sus DTO/consultas dentro de B10. Consumidores esperan el contrato integrado o aplican dependencia coordinada de la guía, sin copiar clases con nombres alternativos. Las definiciones mínimas tempranas pertenecen al alcance de esas mismas tareas.

Gestión posterior puede tener repositorio propio de Daniela, consumiendo las reglas SQL y proyección compartida. Si necesita un cambio en ReservaRepository, identificarlo antes, acordarlo con Andrés y revisarlo dentro de su PR; no implementar versiones incompatibles ni hacer que Luis absorba el código.

## 5. Registro mínimo de coordinación

Antes de cambiar un archivo de otro propietario, anotar en PR/issue o conversación de trabajo conservada:

- Bxx y HU, implementador y rama.
- Ruta exacta y propietario.
- Motivo, alcance, consumidores y pruebas.
- Cambio propuesto y conformidad del propietario, o delegación expresa.
- PR relacionado y orden para evitar ediciones simultáneas.

Si esa coordinación ya existe y sigue vigente, no repetir solicitudes de permiso por cada edición. Si falta, preservar el archivo y continuar en tareas independientes, informando la dependencia. No solicitar que otro integrante envíe su .env para desbloquearse.

## 6. Responsabilidad de corrección y B17

Cada integrante implementa/prueba/documenta/corrige su funcionalidad. La revisión no cambia el autor ni convierte a Luis en implementador general.

Las revisiones se distribuyen entre los tres integrantes y requieren aprobación de otro integrante; Luis coordina la revisión técnica sin ser revisor obligatorio de todos los PR. Los [procedimientos Git](Guia-Trabajo-Colaborativo-La-Mesa.md) son la referencia común.



En B17, Luis coordina revisión técnica e integración; Andrés realiza regresión backend y revisión cruzada; Daniela realiza validación UI, evidencias y documentación. Las pruebas focalizadas pertenecen a B01–B16. Cada autor conserva la corrección de su módulo.

La matriz sirve para coordinar; no es una regla GitHub aplicada ni una garantía de que los permisos remotos ya estén configurados. Los cambios posteriores de propiedad o de instrucciones comunes requieren coordinación y el flujo de PR correspondiente.

## 7. Tipos complementarios propuestos

DTO MesaVista, ReservaRecepcionItem y enum CriterioCliente corresponden a Andrés (B06/B07/B08); enums EstadoReserva/EstadoMesa reflejan únicamente los valores SQL y los coordina Luis con Andrés, que publica las definiciones compartidas necesarias dentro de sus tareas. DTO NotificacionVista, ResultadoEnvio y ComprobanteReserva, y EstadoEnvio, corresponden a Daniela B12/B13/B14. La declaración textual de estos tipos no crea archivos ni asigna a Luis su implementación. Un consumidor utiliza la definición aprobada, no una copia alternativa.

## 8. Criterios particulares B01–B17

Estos criterios describen entregables pendientes; no certifican funcionalidades implementadas. Se conservan los requisitos académicos y los criterios generales de [AGENTS.md](../../../../AGENTS.md#11-definition-of-done).

| Bxx | Historia/alcance | Responsable | Finalización verificable |
|---|---|---|---|
| B01 | HU-03 | Luis | Formulario06 y resultados reales con sp_mesas_disponibles; probar capacidad/intervalo/anticipación/servicio, permiso y ausencia de SQL expuesto. |
| B02 | HU-03 | Daniela | 07/07B seleccionan mesa real y conservan criterios; móvil/teclado y vacío/error; selección no se presenta como bloqueo definitivo. |
| B03 | HU-04 | Andrés | POST por identidad y transacción; código/estado leídos de BD; sin reserva parcial; prueba positiva/negativa y concurrencia verificada antes de integrar. HU04 no completa hasta B12/B13. |
| B04 | HU-06 | Luis | Dos peticiones simultáneas no dejan dos reservas activas; conflictos al confirmar/modificar/reubicar traducidos a mensaje seguro; rollback verificado. |
| B05 | Técnica HU-02/03/04 | Luis | Contratos acordados y versionados solo tras autorización; recálculo de arranque/cambio de día con procedimiento existente, Clock/zone y pruebas de fallos/estados manuales. |
| B06 | HU-02 | Andrés | Alta/edición persistidas, número único/capacidad/ubicación/estados correctos, reducción incompatible rechazada y cliente sin acceso; T8 y variantes. |
| B07 | HU-05 | Andrés | Fecha/orden/filtros/detalle actualizados y acciones autorizadas de confirmar/reubicar sin cruces; T7 y errores. |
| B08 | HU-12 | Andrés | Tres criterios independientes, múltiples/vacío y detalle mínimo; búsqueda parametrizada, sin hash y acceso de cliente rechazado; T9. |
| B09 | HU-08 | Andrés | Completar15/16 edición/confirmación y17 afectado/detalle/vacío según Figma; trazabilidad/autor/fecha y revocación probadas; no rehacer RBAC. |
| B10 | HU-11 | Daniela | 05/09 muestran datos propios reales, orden/estados/vacío/detalle; no confundir JSON puntual con historial; autorización por fila y T2 completo. |
| B11 | HU-07 | Daniela | T5/T6 con propiedad, código inmutable, revalidación/liberación/historial, estados terminales y conflictos; sin borrado o penalización inventada. |
| B12 | HU-04 RF-06 | Daniela | Una fila por reserva en transacción, cero envíos de rollback, bandeja propia y eventos duplicados controlados; estado local/externo e indeterminado distinguidos. |
| B13 | HU-04 diseño08B | Daniela | Comprobante real y PNG ZXing decodificable con código correcto; sin secretos ni contacto innecesario; recurso propio/ajeno probado. |
| B14 | Técnica RF20/RF06 | Daniela | Credenciales privadas; envío externo real y fallo/resultado indeterminado comprobados con evidencia sanitizada; recuperación local conservada. Sin proveedor queda pendiente, no aprobada. |
| B15 | Técnica UI | Daniela | 17 pantallas/variantes pertinentes y6anchos con evidencia de interacción, etiquetas, foco, contraste/área táctil; corregir brechas sin rediseño; límites explícitos de accesibilidad. |
| B16 | Técnica RNF01/02/06 | Andrés | Medir <=3s en condiciones definidas, bloqueo/pool y operación/persistencia; ajustes solo demostrados y evidencia reproducible; revisión de Luis dentro de B17. |
| B17 | Técnica entrega | Compartida | 45 históricas como referencia más nuevas ejecutadas; T1–T11 de aplicación, revisión de secretos/docs/instalación/PR. Revisión/integración de Luis, regresión backend de Andrés y validación UI/documentación de Daniela; cada autor corrige su módulo. |

## 9. Dependencias y orden de implementación

| Etapa | Luis | Andrés | Daniela | Gate |
|---|---|---|---|---|
| Inicial | B05 contratos/sincronización | B06 gestión de mesas | B10 dashboard/historial con IT | Contrato inicial antes de operaciones dependientes; DTO compartido mínimo lo publica su propietario dentro de su tarea. |
| Paralelo | B01 | B08 y prepararB03 | B02 cuandoB01estable | No depender de clases inexistentes ni copiar contratos incompatibles. |
| Motor | B04 junto a versiónB03 | B03 y despuésB07 | B11 tras estabilizar contratos | Integración coordinada sin escritura insegura. |
| Complementos | Revisión/integración B17 | B09 yB16 | B12/B13/B14/B15 | Referencia visual de Daniela,notificaciones/QR reales y calidad. |
| Cierre | B17 | B17 | B17 | Regresión/evidencias de todas las funcionalidades terminadas y único PR final dev→main, salvo entrega parcial solicitada por el instructor. |

Publicar anticipadamente los contratos y DTO mínimos compilables por sus propietarios dentro de las tareas existentes: Luis los de disponibilidad, Andrés ReservaResumen y el núcleo de creación, Daniela los de consulta/notificación. Los consumidores esperan el contrato integrado o coordinan la dependencia según la guía; no crean copias alternativas ni stubs funcionales ficticios. Evitar dependencias circulares entre módulos.

B03/B04: preferir PR separados si B03 demuestra seguridad completa sin esperar a B04; si no, integrar y probar el conjunto antes de incorporarlo a dev. B07/B11 consumen estados y errores estables; B12 conecta la notificación a creación con Andrés y B13 consume la reserva persistida. Las conformidades pendientes están en los contratos.

## 10. Ramas asignadas

Los nombres corresponden a HU oficiales y tareas existentes; no inventan historias ni crean ramas automáticamente. B17 sigue siendo una tarea compartida. La rama de B05 también incorpora estos contratos y documentación común; su publicación no completa la sincronización ni HU-03.

| Responsable | Bxx | Rama propuesta |
|---|---|---|
| Luis | B01 | hu-03_consulta-disponibilidad |
| Daniela | B02 | hu-03_resultados-seleccion-mesas |
| Andrés | B03 | hu-04_creacion-reservas |
| Luis | B04 | hu-06_prevencion-duplicados-overbooking |
| Luis | B05 | hu-03_integracion-horarios-estados |
| Andrés | B06 | hu-02_registro-edicion-mesas |
| Andrés | B07 | hu-05_panel-reservas-dia |
| Andrés | B08 | hu-12_buscar-cliente |
| Andrés | B09 | hu-08_gestion-roles-permisos |
| Daniela | B10 | hu-11_historial-reservas |
| Daniela | B11 | hu-07_cancelacion-modificacion-reservas |
| Daniela | B12 | hu-04_notificaciones-reserva |
| Daniela | B13 | hu-04_comprobante-qr |
| Daniela | B14 | hu-09_verificacion-smtp |
| Daniela | B15 | hu-11_validacion-responsive |
| Andrés | B16 | hu-03_medicion-rendimiento |
| Luis | B17 | Revisión/integración de PR; no nueva rama por revisar |
| Andrés | B17 | hu-08_regresion-backend |
| Daniela | B17 | hu-11_pruebas-ui-documentacion |

## Privacidad documental

Las cargas, estimaciones y justificaciones internas no se versionan. Aplicar la [regla de privacidad](../../../../AGENTS.md#privacidad-documental), también a commits, PR e issues.

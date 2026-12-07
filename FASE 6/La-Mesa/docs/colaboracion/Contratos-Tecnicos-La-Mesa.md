# Contratos técnicos compartidos — La Mesa / B05

Fecha: 7 de diciembre de 2026. Estado: **contratos documentados para conformidad técnica conjunta**, no implementación Java ni API ya disponible.

Referencia técnica: línea base 9741adf2f41d24911101838db1bb53c0e0746a77, incorporada a dev mediante PR#3 y a main mediante PR#4. Las bases técnicas son el código, el SQL académico y los requisitos oficiales conservados. La preparación documental no ejecutó pruebas de producto ni implementó los contratos propuestos.

Documentos relacionados: [propiedad](Matriz-Propiedad-Archivos-La-Mesa.md), [colaboración](Guia-Trabajo-Colaborativo-La-Mesa.md), [agentes](../../../../AGENTS.md).

## 1. Arquitectura y fuentes

Se conserva com.lamesa y sus paquetes controller, service, repository, dto, model, security, config, exception y validation. Modularidad lógica dentro del monolito MVC; no crear un backend REST separado, ORM, microservicio ni framework nuevo. Spring Boot 4.2.0, Java 25, Spring JDBC, Security, Thymeleaf, MySQL 8.4, Maven Wrapper 3.9.11 y ZXing 3.5.4 son las versiones inspeccionadas, no recomendaciones de actualización.

Fuentes normativas: Fase 1 §5; Fase 2 RF-01–20, RN-01–14 y RNF; correcciones de dependencia y alcance de Fase 3; SQL corregido de Fase 4 y modelo; PDF corregido de Fase 5 (17 pantallas/variantes). Ante contradicción, registrar decisión vinculada a esas fuentes; no inventar una HU-13. Configurar parámetros mediante pantalla y generar reportes no son HU formalizadas: requieren aprobación RT-05. No se introduce penalización de cancelación.

## 2. Componentes existentes que deben conservarse

| Existente | Uso y límite |
|---|---|
| AuthService.identidad() | Obtiene long del usuario autenticado; no aceptar id_cliente del formulario de reserva propia. |
| UsuarioAutenticado / UsuariosDetailsService / UsuarioRepository | Identidad, rol, estado y permisos actuales. No inventar un IAM paralelo. |
| IamConfig / VigenciaSesionFilter / SesionesService | Rutas, CSRF, sesiones y revalidación. Coordinar cualquier matcher nuevo con Luis y conservar regresión. |
| PortalController | Mapea /cliente, /recepcion y /admin al mismo portal provisional; perfil y administración ya funcionan. |
| GET /cliente/reservas/{id} | JSON de lectura puntual propia, usado por pruebas. Se conserva el contrato; la nueva pantalla de detalle usa otra ruta. |
| AuthController / DTO RegistroForm, PerfilForm, ClaveForm | Registro/login/recuperación/perfil existentes; no reutilizar esos formularios como formularios de reserva ni rehacerlos. |
| AuditService / PermisosService | Reutilizar contexto transaccional de responsable para operaciones administrativas que lo requieran; no añadir auditoría de todo el restaurante sin requisito. |
| CorreoRecuperacionService / correoExecutor | Recuperación local y canal SMTP configurado por propiedades; no convertir recuperación en notificación de reserva mediante identificadores incompatibles. Reutilizar infraestructura del canal, no una tabla equivocada. |
| TiempoConfig / Clock | Hora America/Bogota; usar Clock inyectado en validaciones y pruebas. |
| ErroresAdvice | IllegalArgumentException → 400; DataAccessException genérica → 503. No dejar que todas las infracciones SQL de negocio se conviertan automáticamente en 503. |
| EsquemaRepository / ComprobacionBaseDatos | Diagnóstico del contrato; no migran ni crean el esquema. |
| SQL y V001 | Original inmutable; V001 agrega soporte IAM. No crear columnas nuevas por conveniencia de DTO. |

La implementación de nuevos controladores puede necesitar liberar los mapeos /cliente y /recepcion hoy presentes en PortalController. Hacerlo como cambio pequeño coordinado, una ruta cada vez, conservando /admin, /mi-perfil y el JSON existente. No registrar dos handlers para el mismo método/ruta.

## 3. Propietarios de componentes propuestos

| Paquete / componente nuevo | Responsable | Uso |
|---|---|---|
| controller.DisponibilidadController, service.DisponibilidadService, repository.DisponibilidadRepository | Luis B01 | Consulta y modelo de resultados. |
| dto.ConsultaDisponibilidadForm, dto.MesaDisponible, dto.IntervaloReserva | Luis B01/B05 | Contrato compartido de disponibilidad e intervalo. |
| service.SincronizacionMesasService y configuración de scheduling necesaria | Luis B05 | Recálculo con el procedimiento existente, no otro motor de estados. |
| controller.ReservaController, service.ReservaService, repository.ReservaRepository, dto.CrearReservaForm | Andrés B03 | Único núcleo de creación. No crear un segundo ReservaService. |
| dto.ReservaResumen | Andrés B03, coordinado con Luis y Daniela | Proyección común de salida; no contiene hash, credenciales ni campos de sesión. |
| controller.MesaController, service.MesaService, repository.MesaRepository, dto.CrearMesaForm, dto.EditarMesaForm | Andrés B06 | Gestión de mesas. |
| controller.RecepcionController, service.RecepcionService, repository.RecepcionRepository, dto.FiltroRecepcionForm, dto.ReubicarReservaForm | Andrés B07 | Panel, confirmación y reubicación autorizados. |
| controller.BusquedaClienteController, service.BusquedaClienteService, repository.BusquedaClienteRepository, dto.BusquedaClienteForm, dto.ClienteResumen | Andrés B08 | Búsqueda operativa; porCorreo del login no sustituye este caso. |
| templates/disponibilidad/resultados.html y selección 07B, CSS/JS de selección | Daniela B02, contrato con Luis | Vista consumida por DisponibilidadController; no reserva por sí sola. |
| controller.ClienteController, service.ConsultaReservaService, repository.ConsultaReservaRepository, dto.HistorialReservaItem | Daniela B10 | Dashboard, historial y detalle propio; se coordina con ReservaResumen. |
| controller.GestionReservaController, service.GestionReservaService, repository.GestionReservaRepository, dto.ModificarReservaForm | Daniela B11 | Modificación/cancelación posteriores; reutiliza SQL, no replica generación ni crea ReservaService alternativo. |
| controller.NotificacionController, service.NotificacionReservaService, repository.NotificacionRepository, dto.NotificacionVista | Daniela B12 | Persistencia/bandeja/envío coordinado; canal independiente del proveedor. |
| service.EntregaNotificacionService y su contrato de envío | Daniela B12/B14 | Adaptación al correo configurado; nombres no implican un proveedor elegido. |
| controller.ComprobanteController, service.ComprobanteService | Daniela B13 | HTML y PNG QR con ZXing existente. |
| exception.ReservaReglaException, exception.RecursoNoEncontradoException y manejo de errores específico | Luis B04, con implementadores | Nombres propuestos; traducción segura de errores, sin SQL crudo. |

Son propuestas de archivos **todavía no creados**. Todos pertenecen a las capas actuales. La separación de repositorios de gestión y creación reparte archivos; la única fuente de validación concurrente sigue siendo MySQL. Si se decide compartir un repositorio, coordinar explícitamente su modificación con Andrés, sin trasladarle automáticamente la implementación B11 de Daniela.

## 4. Tipos y DTO

Los formularios de entrada serán objetos de binding/Bean Validation al estilo existente; las proyecciones de salida podrán ser records. Las siguientes son especificaciones de campos, no archivos Java implementados:

| Tipo propuesto | Campos |
|---|---|
| IntervaloReserva | LocalDate fecha; LocalTime horaInicio; LocalTime horaFin; int personas. |
| ConsultaDisponibilidadForm | Mismos cuatro campos del intervalo. |
| MesaDisponible | long idMesa; int numero; int capacidad; String ubicacion. |
| CrearReservaForm | long idMesa; LocalDate fecha; LocalTime horaInicio; LocalTime horaFin; int personas. **Sin idCliente, codigoUnico, estado ni idReserva asignable.** |
| ModificarReservaForm | long idMesa; LocalDate fecha; LocalTime horaInicio; LocalTime horaFin; int personas. El idReserva va por ruta; el idCliente no se recibe. |
| ReservaResumen | long idReserva; String codigoUnico; long idMesa; int numeroMesa; LocalDate fecha; LocalTime horaInicio; LocalTime horaFin; int personas; EstadoReserva estado; LocalDateTime fechaCreacion. |
| HistorialReservaItem | Identificadores/datos de ReservaResumen necesarios para lista/detalle; nunca datos de otro cliente. |
| CrearMesaForm | int numero; int capacidad; String ubicacion. Estado inicial LIBRE del esquema. |
| EditarMesaForm | int numero; int capacidad; String ubicacion; estado manual opcional según §7. No recibir id por duplicado. |
| FiltroRecepcionForm | LocalDate fecha; EstadoReserva estado opcional. |
| ReubicarReservaForm | long idMesa. Mantiene el cliente/código/intervalo ya persistidos; no es una creación a nombre de terceros. |
| BusquedaClienteForm | CriterioCliente criterio (NOMBRE, TELEFONO, CORREO); String texto. |
| ClienteResumen | long idCliente; String nombre; String telefono; String correo; estado si lo exige el detalle autorizado. Nunca contrasena_hash. |
| NotificacionVista | long idNotificacion; long idReserva; String codigoReserva; String tipo; String mensaje; LocalDateTime fechaEnvio nullable; EstadoEnvio estadoEnvio. |
| ComprobanteReserva | Datos mínimos de ReservaResumen para el titular y código de QR; sin teléfono/correo si no son necesarios. |
| ResultadoEnvio | Modo de canal LOCAL o SMTP, resultado técnico CONFIRMADO, FALLIDO o INDETERMINADO y referencia técnica no secreta. No es un nuevo estado de la tabla. |

IDs Java long compatibles con identidades existentes, pero la BD usa INT: validar positivos y dentro de su rango antes de escribir; no asumir BIGINT ni migrar solo por usar long. numero/capacidad/personas positivos, sin máximo de negocio inventado. ubicacion no vacía, máximo50 caracteres del SQL. Nombre/correo/teléfono de búsquedas respetan tamaños100/120/20 al normalizar según criterio.

Fechas ISO yyyy-MM-dd; horas locales HH:mm o HH:mm:ss, sin fracción de segundo y sin offset en los formularios. No redondear a franjas inventadas de15/30 minutos. Un intervalo corresponde a la misma fecha, fin > inicio, semántica [inicio,fin): dos intervalos contiguos no se cruzan. No soportar madrugada cruzando de fecha si el esquema/horario no lo permite.

## 5. Firmas propuestas de servicios y repositorios

Interfaces de contrato en texto; la implementación deberá comprobar autorización y validación, no confiar en el controlador:

    DisponibilidadService.consultar(ConsultaDisponibilidadForm form) : List<MesaDisponible>
    DisponibilidadRepository.consultar(IntervaloReserva intervalo) : List<MesaDisponible>
    SincronizacionMesasService.sincronizar() : void

    MesaService.listar() : List<MesaVista>
    MesaService.crear(CrearMesaForm form) : MesaVista
    MesaService.editar(long idMesa, EditarMesaForm form) : MesaVista

    ReservaService.crear(CrearReservaForm form) : ReservaResumen
    ReservaRepository.insertar(long idClienteInterno, CrearReservaForm form) : long

    ConsultaReservaService.historialPropio() : List<HistorialReservaItem>
    ConsultaReservaService.detallePropio(long idReserva) : ReservaResumen
    ConsultaReservaService.detalleRecepcion(long idReserva) : ReservaResumen

    GestionReservaService.modificarPropia(long idReserva, ModificarReservaForm form) : ReservaResumen
    GestionReservaService.cancelarPropia(long idReserva) : ReservaResumen

    RecepcionService.listar(FiltroRecepcionForm form) : List<ReservaRecepcionItem>
    RecepcionService.confirmar(long idReserva) : ReservaResumen
    RecepcionService.reubicar(long idReserva, ReubicarReservaForm form) : ReservaResumen

    BusquedaClienteService.buscar(BusquedaClienteForm form) : List<ClienteResumen>

    NotificacionReservaService.registrarCreacion(long idReservaInterno) : void
    NotificacionReservaService.listarPropias() : List<NotificacionVista>
    EntregaNotificacionService.entregar(long idNotificacionInterno) : ResultadoEnvio

    ComprobanteService.obtenerPropio(long idReserva) : ComprobanteReserva
    ComprobanteService.generarQrPropio(long idReserva) : byte[]

MesaVista agrega estado operativo al catálogo mínimo; ReservaRecepcionItem agrega cliente/telefono estrictamente para personal autorizado. Esas proyecciones quedan con Andrés, no son entidades ORM. Los argumentos "Interno" solo circulan entre componentes confiables; no son parámetros públicos elegidos por el navegador.

Los servicios públicos extraen identidad mediante UsuarioAutenticado/AuthService.identidad(). Un repositorio puede recibir idClienteInterno ya validado y enlazarlo con JdbcTemplate. Nadie recibe un idCliente público para crear/modificar/cancelar una reserva propia. Confirmación/reubicación de recepción conserva el idCliente existente, no lo sustituye.

ConsultaReservaService se puede reutilizar al devolver la reserva recién insertada: su lectura participa en la transacción activa REQUIRED, sin REQUIRES_NEW ni publicación de un recurso antes del commit. La implementación no debe formar dependencias circulares entre ReservaService y GestionReservaService.

## 6. Rutas MVC y permisos

Todas las rutas siguientes son **propuestas**, salvo las marcadas existentes. Respuesta por defecto: plantilla Thymeleaf/modelo; tras POST exitoso PRG con redirect303. No crear un namespace /api ni una SPA.

| HTTP y ruta | Entrada / resultado | Regla obligatoria |
|---|---|---|
| GET /disponibilidad | Formulario06 | Rol CLIENTE/RECEPCIONISTA/ADMINISTRADOR y CONSULTAR_DISPONIBILIDAD. |
| GET /disponibilidad/resultados | fecha,horaInicio,horaFin,personas → resultados07/07B | Mismo permiso; solo un cliente con permiso propio ve acción de reservar. |
| GET /cliente/reservas/nueva | Intervalo e idMesa → confirmación08 | CLIENTE + GESTIONAR_RESERVAS_PROPIAS; los datos no garantizan disponibilidad. |
| POST /cliente/reservas | CrearReservaForm → detalle/comprobante de reserva persistida | Mismo rol/permiso, identidad de sesión y CSRF. |
| GET /cliente | Dashboard05 | Se coordina sustitución del mapeo provisional; mantener autorización existente. |
| GET /cliente/reservas | Historial09 por identidad | CLIENTE + GESTIONAR_RESERVAS_PROPIAS. |
| GET /cliente/reservas/{id} | **Existente**, JSON propio | Conservar y no reemplazar su respuesta por HTML. |
| GET /cliente/reservas/{id}/detalle | Plantilla de detalle | Propiedad y permiso propio; ajena →404. |
| GET /cliente/reservas/{id}/editar | Formulario10 propio | Propiedad; reserva activa. |
| POST /cliente/reservas/{id}/modificar | ModificarReservaForm → detalle | Propiedad validada dentro de la transacción y CSRF. |
| POST /cliente/reservas/{id}/cancelar | Sin campos de negocio; solo ruta y CSRF → historial/detalle | Propietario, estado activo y conservación de fila. |
| GET /recepcion | Panel12 con fecha/estado | RECEPCIONISTA o ADMINISTRADOR, VER_PANEL_RESERVAS. |
| GET /recepcion/reservas/{id}/detalle | Detalle de gestión autorizado | Misma guardia de panel; no utilizar el método de detalle propio para acceder como tercero. |
| POST /recepcion/reservas/{id}/confirmar | id de ruta → panel/detalle | Guardia de panel + GESTIONAR_RESERVAS_TODAS + CSRF. |
| POST /recepcion/reservas/{id}/reubicar | ReubicarReservaForm | Misma autorización de gestión general. |
| GET /recepcion/mesas | Pantalla13 | RECEPCIONISTA o ADMINISTRADOR y GESTIONAR_MESAS. |
| POST /recepcion/mesas | CrearMesaForm | Mismos permisos y CSRF. |
| GET /recepcion/mesas/{id}/editar | Formulario de edición | Mismos permisos. |
| POST /recepcion/mesas/{id}/editar | EditarMesaForm | Mismos permisos, CSRF y restricciones de reservas activas. |
| GET /recepcion/clientes | criterio,texto → pantalla14 | RECEPCIONISTA o ADMINISTRADOR y BUSCAR_CLIENTES. |
| GET /recepcion/clientes/{id}/detalle | Detalle limitado del cliente seleccionado | Mismos permisos; no exponer hashes/recuperaciones. |
| GET /cliente/notificaciones | Bandeja05B | Propiedad por sesión + permiso propio. |
| GET /cliente/reservas/{id}/comprobante | Pantalla08B | Propiedad por sesión + permiso propio. |
| GET /cliente/reservas/{id}/qr | image/png | Misma propiedad; Cache-Control privado/no-store. |

IAM actual añade VER_PANEL_RESERVAS a todo /recepcion/** y GESTIONAR_RESERVAS_PROPIAS a todo /cliente/**. Decisión comunicada: aplicar matchers específicos por ruta/método antes del matcher general y mínimo privilegio conforme a los requisitos oficiales. /disponibilidad y sus resultados requieren roles autorizados y CONSULTAR_DISPONIBILIDAD; /recepcion/mesas/** requiere el rol autorizado y GESTIONAR_MESAS; /recepcion/clientes/** requiere el rol autorizado y BUSCAR_CLIENTES, sin añadir VER_PANEL_RESERVAS únicamente por compartir prefijo. El panel y la gestión de reservas mantienen las guardias de su caso de uso definidas en la tabla; las operaciones propias mantienen permiso y propiedad. No eliminar una guardia exigida por el requisito ni relajar seguridad para desbloquear la UI. No basta añadir @PreAuthorize cuando un matcher previo sigue imponiendo una condición distinta; anyRequest().authenticated() no sustituye permisos específicos. Luis coordina el ajuste en IamConfig con cada propietario y pruebas positivas/negativas. Los matchers no se modifican en esta incorporación documental.

Catálogo reutilizable: CONSULTAR_DISPONIBILIDAD, GESTIONAR_RESERVAS_PROPIAS, EDITAR_PERFIL_PROPIO, GESTIONAR_MESAS, VER_PANEL_RESERVAS, GESTIONAR_RESERVAS_TODAS, BUSCAR_CLIENTES, GESTIONAR_USUARIOS_ROLES, CONFIGURAR_RESTAURANTE. Ningún permiso nuevo por etiqueta del mockup.

Las páginas de administración y /mi-perfil mantienen sus rutas existentes. No inventar creación de reservas por un administrador/recepcionista indicando un cliente arbitrario: no forma parte del contrato de reserva propia. No añadir "marcar notificación leída" ni confundir estado_envio con lectura: el esquema no tiene ese atributo.

## 7. Estados y consultas

Reserva: PENDIENTE→CONFIRMADA/CANCELADA; CONFIRMADA→CANCELADA/FINALIZADA. CANCELADA y FINALIZADA no se reactivan ni se modifican sus datos. El trigger ya impide esas operaciones; crear una nueva reserva si corresponde al caso autorizado. No DELETE físico. FINALIZADA se conserva como estado del modelo; no inventar un botón/ruta de finalización sin confirmar alcance del diseño.

Mesa: LIBRE, RESERVADA, OCUPADA, INACTIVA, MANTENIMIENTO. RESERVADA es resumen derivado de confirmadas de **hoy**. Crear con LIBRE; edición manual propone LIBRE/OCUPADA/INACTIVA/MANTENIMIENTO, con recálculo posterior que puede volver a RESERVADA si corresponde. No utilizar ese valor almacenado para decidir disponibilidad futura: se utiliza sp_mesas_disponibles y la validación del INSERT/UPDATE. Los procedimientos preservan OCUPADA/INACTIVA/MANTENIMIENTO; no adjudicarles una transición automática que no ejecutan.

Historial propio: WHERE id_cliente = identidad, ORDER BY fecha DESC,hora_inicio DESC,id_reserva DESC. Panel: fecha requerida (por defecto hoy Bogotá), estado opcional enumerado, ORDER BY hora_inicio,numero_mesa,id_reserva. La consulta siempre es parametrizada.

Compatibilidad de vistas: v_panel_reservas no expone id_reserva/id_mesa; v_historial_cliente no expone id_reserva ni hora_fin. No mapear columnas inexistentes. Para enlaces/detalle se puede complementar con reservas/mesas/usuarios mediante JOIN preparado usando código único o consultar esas tablas con proyección mínima. No editar el SQL original para adaptar una vista al DTO. Filtrar identidad en la consulta: ninguna vista aisla por sí sola al cliente.

Búsqueda: columnas elegidas mediante enum/whitelist, nunca SQL de columna enviado por usuario. LIKE con comodines escapados y parámetros; no concatenar texto. Normalizar correo/teléfono con criterios compatibles con AuthService; no imponer a un prefijo de búsqueda el mínimo de7 dígitos del registro. Buscar clientes del rol CLIENTE, incluidos inactivos para consulta autorizada; crear reserva exige cliente activo según SQL.

## 8. Transacciones y concurrencia

Creación, modificación, cancelación, confirmación y reubicación son servicios @Transactional con propagación REQUIRED. Un solo hilo/transacción para la escritura JDBC y la lectura del resultado. Sin commits manuales dentro del repositorio; no combinar un INSERT autocommit con una segunda actualización de estado.

INSERT omite codigo_unico y estado para que el trigger genere ambos; obtener id mediante KeyHolder/getGeneratedKeys y leer el registro por ese ID. Nunca MAX(id_reserva), contador Java ni LAST_INSERT_ID en otra conexión. La fila, código/secuencia, recálculos del trigger y notificación registrada en esa misma transacción deben revertirse en conjunto al fallar. Los saltos de AUTO_INCREMENT tras rollback no se consideran reserva parcial.

La consulta previa o selección de mesa es informativa. El INSERT/UPDATE vuelve a validar en MySQL: no sustituir sp_validar_reserva, bloqueos de mesa y restricciones por un if de Java. Reutilizar los triggers que llaman al procedimiento; no ejecutar el procedimiento de escritura en autocommit para luego insertar "confiando" en ese resultado.

Para modificación propia, seleccionar por idReserva+idCliente en la transacción (FOR UPDATE) y comprobar estado; UPDATE vuelve a incluir la condición de propietario. Cancelación también conserva propiedad dentro de la transacción. No permitir mass assignment de codigo/cliente/estado. Recepción tiene un caso separado de gestión general autorizado; tampoco modifica el código ni el propietario.

Reubicación puede necesitar varias filas de mesa: respetar el bloqueo del SQL existente, mantener transacciones cortas y traducir deadlocks/timeouts. No inventar un orden incompatible sin prueba; Luis B04 prueba carreras, confirmaciones y reubicaciones sobre el mismo esquema. No hacer reintentos automáticos de creación ante un commit de resultado desconocido.

## 9. Errores seguros

| Situación | Propuesta MVC |
|---|---|
| Bean Validation del formulario | Misma plantilla con BindingResult/errores junto al campo, HTTP200 como patrón actual de registro/perfil. |
| Parámetro GET inválido o ID fuera de rango | 400 y explicación segura; sin stacktrace. |
| Sin sesión | Redirección al login según Security. |
| Sin rol/permiso o CSRF | 403; no relajar filtros. |
| Recurso propio inexistente/ajeno | 404 en lectura y escritura, sin confirmar existencia ajena. |
| Regla de reserva o carrera que impide completar | 409 con mensaje de negocio y datos seguros para reintentar conscientemente. |
| Correo/teléfono/número de mesa duplicado | Error de campo seguro cuando se puede identificar la restricción; nada de mostrar SQLException. |
| BD no disponible / error de infraestructura | 503 genérico, log técnico sanitizado. |

SQLException1644/SQLSTATE45000 puede representar varias reglas, no solo solapamiento. No inferir de ese único código que siempre "la mesa está ocupada". Mensaje base propuesto: "No se pudo completar la reserva con los datos o la disponibilidad actuales. Revisa la fecha, el horario y la mesa." Los errores de formato/capacidad detectables antes se asocian al campo; MySQL vuelve a validar al guardar.

Deadlock1213/40001 o timeout1205 se traducen a conflicto temporal sin filtrar SQL y sin asumir éxito. DuplicateKey1062 se identifica por operación/restricción conocida; no esconder un error inesperado de secuencia como si fuera validación del usuario. Capturar y traducir a excepciones de negocio no comprobadas para conservar rollback; no consumir la excepción y devolver éxito desde la transacción.

ErroresAdvice existente conserva los fallos generales. El manejo específico de reserva debe reconocer excepciones de negocio traducidas y no competir ambiguamente con el handler genérico.

## 10. Notificación y SMTP: contrato de persistencia y entrega

B12 agrega un registro de creación a notificaciones dentro de la misma transacción de ReservaService. registrarCreacion exige transacción activa (propuesta MANDATORY), inserción parametrizada y UNIQUE(id_reserva). Un evento repetido no crea otra fila ni dispara otro envío si la notificación ya fue registrada. Ese pequeño punto de conexión en ReservaService se identifica y coordina con Andrés antes de que Daniela lo cambie; no transfiere a Luis el trabajo B12.

El envío externo ocurre **solo después del commit**. Reutilizar patrón TransactionSynchronization/afterCommit y el executor existente con límites; no llamar SMTP desde una transacción de creación ni enviar tras un rollback. Si se cae el proceso entre commit y encolado, la fila PENDIENTE sigue visible: no afirmar entrega.

Estado persistido actual: PENDIENTE/ENVIADA/FALLIDA. ENVIADA significa aceptación técnica confirmada por el canal, no lectura del destinatario. proveedor, credenciales y prueba externa se definen en B14 de Daniela. Mientras tanto recuperación conserva MAIL_MODE=local; la notificación nueva usa su contrato de canal y un modo de prueba explícito, sin etiquetar la salida local como SMTP real. El estado local del transporte NO se agrega al ENUM sin migración acordada; una representación local no se marca ENVIADA externa.

Duplicados: UNIQUE protege la fila, no hace idempotente SMTP. Propuesta base para un único proceso: exclusión de entrega por idNotificacion, comprobar estado y despachar únicamente el primer registro; omitir los ya ENVIADA. Message-ID estable por notificación puede ayudar trazabilidad, pero no garantiza deduplicación del proveedor. No reenviar automáticamente un resultado INDETERMINADO (por ejemplo, conexión cortada tras aceptación posible): conservar evidencia técnica sanitizada y revisión por responsable antes de reintentar. No prometer "exactly once".

Después de reiniciar, una fila PENDIENTE no demuestra ausencia de un intento externo: pudo haber aceptación SMTP antes de guardar su resultado. No barrer pendientes para reenviar ciegamente ni olvidar la incertidumbre al perder estado en memoria; conservar evidencia saneada y revisión del responsable. Si B12/B14 necesita recuperación automática tras reinicio, documentar y acordar antes un registro durable de intentos/estados y su migración aditiva; esta incorporación no lo implementa.

La persistencia durable de intentos/reintentos o despliegue con varias instancias exigiría una decisión/migración aditiva específica; no se introduce una cola/framework ni nueva arquitectura ahora. La prohibición de reenvío automático ante incertidumbre es una decisión comunicada; la aceptación conjunta del contrato completo y cualquier mecanismo durable siguen pendientes, no razón para detener disponibilidad, mesas o historial. B12 debe probar rollback sin envío, evento repetido, fallo confirmado y resultado indeterminado. B03 aislada sigue siendo incremento parcial de HU-04 hasta integrar la notificación comprometida.

## 11. QR

Generar image/png con ZXing existente, a partir de codigo_unico leído de la reserva autorizada. Payload mínimo: código de reserva; no nombre, correo, teléfono, contraseñas, tokens de sesión, RECOVERY_SECRET ni credenciales. El código/QR no es un mecanismo de autenticación y no habilita un lookup público nuevo.

El endpoint valida propietario incluso si ya se validó la página HTML; no confiar en id oculto ni en URL difícil de adivinar. No usar servicios externos para renderizar el QR. B13 valida decodificación, correspondencia del código y 403/404 ante acceso indebido. No persistir imagen/QR en BD sin necesidad aprobada.

## 12. Sincronización de mesas B05

Propuesta con las herramientas actuales: SincronizacionMesasService llama CALL sp_sincronizar_estados_mesas() en transacción propia corta, después de la verificación de BD al arrancar y con ejecución diaria a00:00 America/Bogota mediante scheduling de Spring. No agrega tablas, EVENT MySQL ni otro framework. Es la decisión comunicada para implementar B05 con pruebas; el disparador no existe aún.

Ante fallo no se registra un éxito ficticio: log sanitizado y recuperación controlada cada 60 segundos hasta completar el recálculo pendiente, sin ejecuciones superpuestas. La frecuencia y el arranque/00:00 son decisiones comunicadas; su documentación no constituye conformidad expresa de Andrés o Daniela ni implementación. Reiniciar después de una noche apagado obliga al recálculo de arranque. El procedimiento es idempotente respecto a su resultado y preserva estados manuales; su costo se mide en B16.

Los triggers existentes mantienen el resumen tras inserciones/cambios de reserva. El proceso diario corrige el cambio de fecha, no finaliza automáticamente reservas ni convierte mesas en OCUPADA. Consultar disponibilidad futura siempre usa el procedimiento por intervalo. Evitar convertir cada GET de disponibilidad en una escritura de recálculo masivo.

## 13. Comunicación y secuencia de integración

Controlador → servicio autorizado/transaccional → repositorio JDBC → SQL existente. Modelos Thymeleaf reciben DTO saneados. Compartir intervalos/proyecciones explícitas, no Connection, HttpSession, SecurityContext mutable ni entidades con hash entre módulos.

1. B05 publica este contrato aprobado en documentación mediante el flujo acordado, cuando se autorice; no implementarlo todo ni asignar a Luis todo componente nuevo.
2. Luis entrega B01; Daniela conecta B02 a sus resultados; Andrés crea B03 consumiendo contrato.
3. Luis B04 comprueba conflictos y carreras sobre la versión de creación de Andrés. No integrar escritura insegura a dev ni main.
4. Andrés B07 y Daniela B11 usan los mismos estados/errores SQL y contratos estables.
5. Daniela B12 conecta notificación transaccional, B13 el comprobante y B14 el proveedor.
6. Cada autor prueba/corrige su módulo; la revisión técnica de Luis en B17 no transfiere la implementación de módulos ajenos.

B03/B04: preferir PR separados cuando B03 demuestre seguridad completa por sí misma; si requiere B04 para ser segura, integrar el conjunto revisado y probado. Véase la [guía](Guia-Trabajo-Colaborativo-La-Mesa.md#10-dependencias-todavía-no-integradas-y-b03b04) para coordinar las dependencias preservando autores y sin publicar escrituras inseguras. Ningún contrato anterior se considera publicado o ejecutado por el solo hecho de figurar aquí.

Los procedimientos de ramas, staging limitado a la tarea, revisiones y entrega se centralizan en la [guía colaborativa](Guia-Trabajo-Colaborativo-La-Mesa.md).

Cada autor conserva implementación, pruebas y correcciones; la revisión se distribuye entre los tres y no transfiere módulos a Luis.

## 14. Estado de decisiones y conformidad

Quedan documentadas las decisiones comunicadas por Luis: matchers específicos y mínimo privilegio; B03/B04 separadas solo si B03 demuestra seguridad completa, conjuntas cuando sea necesario; sincronización al arrancar y a las 00:00 America/Bogota, recuperación cada 60 segundos sin solapamiento; no reenvío automático indeterminado ni reintentos ciegos tras reinicio; contratos/DTO mínimos anticipados por sus propietarios y sin ciclos entre módulos.

No consta conformidad expresa de Andrés y Daniela con el conjunto de contratos, rutas/DTO y propiedad: no declararla obtenida. Los detalles de implementación demostrados durante cada tarea se registran en su PR antes de cambiar componentes ajenos. Cualquier persistencia durable de intentos o soporte multiinstancia requiere decisión y migración aditiva específica en B12/B14; no se crea infraestructura aquí.

Proveedor SMTP aplazado a B14 de Daniela, sin bloquear tareas independientes. Daniela verifica y comparte las especificaciones Figma dentro de sus tareas. Esta documentación no declara implementado ningún componente nuevo ni acredita pruebas de producto nuevas.

## Privacidad documental

No publicar estimaciones, cargas ni justificaciones internas, rutas personales, credenciales o enlaces privados. Aplicar la [regla común](../../../../AGENTS.md#privacidad-documental), también a commits, PR e issues.

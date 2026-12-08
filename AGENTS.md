# AGENTS.md — La Mesa

Instrucciones comunes de trabajo para este repositorio. La incorporación documental está autorizada por Luis; no declara conformidad expresa de Andrés o Daniela con los contratos ni implementación de las funcionalidades propuestas.

Referencias desde la raíz Git: [contratos técnicos](FASE%206/La-Mesa/docs/colaboracion/Contratos-Tecnicos-La-Mesa.md), [guía colaborativa](FASE%206/La-Mesa/docs/colaboracion/Guia-Trabajo-Colaborativo-La-Mesa.md), [matriz y criterios B01–B17](FASE%206/La-Mesa/docs/colaboracion/Matriz-Propiedad-Archivos-La-Mesa.md) y [ejecución](FASE%206/La-Mesa/README.md).

## 1. Contexto y alcance académico

La Mesa es el proyecto integrador SENA ADSO Grupo2. Aplicación: FASE 6/La-Mesa. La línea base publicada por PR#3/#4 contiene IAM, infraestructura y pruebas, no el restaurante completo. Fuentes oficiales: documentos de FASE1–5 de raíz, SQL corregido, reference/, PDF corregido de diseño y decisiones técnicas aprobadas. No sustituir requisitos por nombres de clases o tablas.

Se reconoce el trabajo previo de luisbuitrago-hub en la línea base, HU-01/HU-09/HU-10 y componentes descritos en la matriz. No inventar aportes de otros integrantes ni modificar historia/autores. RF-20 no tiene HU-13. Configuración mediante pantalla, reportes, pagos, cocina, inventario, facturación y penalizaciones no aprobadas quedan fuera.

## 2. Antes de modificar código

1. Identificar responsable humano, Bxx/HU y alcance autorizados en la conversación/issue.
2. Ejecutar en modo lectura git status --short --branch y git branch --show-current; confirmar raíz Git y carpeta de aplicación.
3. Verificar rama HU asignada, contrato vigente y propietario de archivos. No desarrollar directamente en main/dev.
4. Si hay cambios pendientes de otra persona, preservarlos y comunicar qué archivos se encontraron. No descartarlos, sobreescribirlos ni guardarlos automáticamente en stash.
5. Si no existe rama o autorización para crearla, no crear una por iniciativa. Continuar lectura/diseño que no dependa de ella y comunicar el requisito.
6. Antes de editar componente ajeno, identificar el cambio y coordinarlo. Una conformidad/delegación ya documentada y vigente evita pedir el mismo permiso otra vez.
7. Distinguir trabajo realizado de propuesto, probado de no ejecutado y fuente oficial de decisión técnica.

No usar comandos destructivos para "limpiar": git reset --hard, git clean -fd, restore/checkout masivos ni borrado recursivo de trabajo. No eliminar archivos/datos/volúmenes del usuario. Un conflicto se resuelve con revisión coordinada, no con ours/theirs automático.

## 3. Arquitectura obligatoria

Conservar Java25, Spring Boot/las versiones del pom.xml, MVC/arquitectura por capas y monolito modular, Spring Security/IAM/RBAC existentes, Spring JDBC/JdbcTemplate, MySQL8.4, Thymeleaf/HTML/CSS/JavaScript, Wrapper, Docker/Compose, UTF-8 y America/Bogota.

No ORM adicional, framework alternativo, microservicios, SPA/backend REST separado ni actualización de plataforma sin aprobación. Usar paquetes actuales com.lamesa.controller/service/repository/dto/model/security/config/exception/validation. Las propuestas de nuevos componentes completan funcionalidades faltantes; no justifican refactorizar lo que funciona.

## 4. Convenciones y contratos

- Nombres de clases/DTO/rutas, tipos y firmas según los [contratos técnicos](FASE%206/La-Mesa/docs/colaboracion/Contratos-Tecnicos-La-Mesa.md), distinguiendo las propuestas de los componentes existentes. No atribuir aprobación ajena.
- Java con validación de servidor, nombres coherentes en español como el proyecto, imports explícitos cuando ayuden y métodos transaccionales por caso de uso. No exigir una reformatación masiva de la línea base.
- Formularios de binding acotados; DTO de salida sin hashes, sesiones o credenciales.
- ID positivo compatible con INT SQL, LocalDate/LocalTime del intervalo y LocalDateTime de Bogotá donde el SQL usa DATETIME; usar Clock inyectado.
- Intervalo mismo día [inicio,fin), fin>inicio. No inventar franjas, límites de aforo o multas.
- Controlador MVC → servicio autorizado/transaccional → repositorio JDBC parametrizado; vistas Thymeleaf y PRG en POST.
- Conservar GET /cliente/reservas/{id} JSON existente; nuevo detalle HTML en /cliente/reservas/{id}/detalle.
- Antes de agregar /cliente o /recepcion a un nuevo controlador, coordinar su mapeo actual en PortalController y evitar handlers duplicados.
- Recordar los permisos adicionales que los prefijos actuales exigen; anyRequest().authenticated() no sustituye la autorización específica.

Si el contrato no está aún integrado, no crear un método/servicio paralelo incompatible o un stub que simule resultados. Publicar/consumir la definición coordinada o esperar el incremento necesario.

## 5. Seguridad

La identidad propia procede de UsuarioAutenticado/AuthService.identidad(), nunca idCliente del formulario. Comprobar rol+permiso+propietario en servidor para lectura y escritura, incluida consulta de QR. Las vistas SQL no aislan clientes automáticamente: filtrar por identidad con parámetros.

Conservar CSRF, BCrypt, bloqueo, invalidación/revalidación de sesión, cookies, CSP y manejo de errores existentes. UI oculta no es autorización. No relajar seguridad para hacer pasar un test. No dar root ni TRIGGER al usuario web.

No publicar/copiar a docs/chat/PR .env, contraseñas, SMTP, RECOVERY_SECRET, tokens, correos/códigos de recuperación, dumps privados o logs con datos sensibles. .env.example solo lleva marcadores. No git add -f para saltar protección. No hacer inspect/config expandido en una salida compartida si muestra entorno; seleccionar metadatos o config --quiet.

Los QR usan el código real de reserva autorizado, sin secretos ni contacto innecesario. No activar un lookup público nuevo por conocer el código. SMTP no se considera verificado sin entrega real; MAIL_MODE=local no prueba correo externo.

## 6. Reglas SQL y transacciones

SQL académico original y referencias son inmutables; verificar manifiesto cuando corresponda. Migraciones aditivas nuevas solo por necesidad demostrada y coordinación, sin editar V001 ya aplicada ni borrar volúmenes para reimportar.

Reutilizar sp_mesas_disponibles y sp_validar_reserva/triggers/restricciones de reservas. No duplicar generación de código, secuencia, estado inicial o concurrencia en Java. El INSERT omite codigo/estado, recupera clave generada y lee resultado en la misma transacción. No MAX(id) para identificar la fila recién creada.

La selección visual no garantiza disponibilidad al guardar. Crear/modificar/confirmar/reubicar/cancelar en transacciones de servicio; evitar autocommit parcial o capturar error y devolver éxito. Modificación/cancelación propia valida propiedad dentro de la transacción. Cancelar conserva fila e historial; cancelada/finalizada no se reactiva ni se edita. Preservar transiciones SQL existentes.

No devolver SQLException al usuario. Regla1644/45000 no significa siempre solapamiento; traducir a error de negocio seguro. Deadlocks/timeouts no son éxito y no autorizan reintento automático de un commit desconocido.

Sincronizar con sp_sincronizar_estados_mesas en B05: al arrancar y diariamente a las 00:00 America/Bogota; ante fallo, recuperación controlada cada 60 segundos, sin ejecuciones superpuestas. Es una decisión documental para implementar y probar, no código existente. Estado operativo actual no es disponibilidad de un intervalo futuro. Conservar estados manuales y zona del proceso/DB. No asumir columnas que faltan en v_panel_reservas/v_historial_cliente; complementar consultas sin tocar originales.

Notificación de creación se registra en la transacción y se entrega después del commit. UNIQUE(id_reserva) evita filas repetidas, no garantiza exactamente una entrega SMTP. Aplicar política aprobada de idempotencia y resultado indeterminado; no enviar por rollback ni reintentar ciegamente. No reenviar automáticamente un resultado indeterminado ni reintentar ciegamente pendientes tras reiniciar; ver el contrato de entrega. Proveedor aplazado a B14.

## 7. Propiedad y responsabilidades técnicas

Las responsabilidades técnicas y la propiedad de archivos se coordinan según la matriz común; no atribuir implementaciones a quien no las realizó.

- Luis B01/B04/B05 y B17: disponibilidad, contratos, sincronización, concurrencia y revisión/integración. No es implementador de todos los módulos.
- Andrés B03/B06/B07/B08/B09/B16 y B17: **único ReservaService de creación**, mesas, recepción, búsqueda, cierre admin y rendimiento.
- Daniela B02/B10/B11/B12/B13/B14/B15 y B17: selección visual, portal/historial, gestión posterior, notificaciones/QR/SMTP y coordinación visual/Figma.
- PortalController, seguridad, DTO compartidos, la-mesa.css, fragments/iam.html, SQL/migraciones, POM, Docker/Compose y documentación necesitan coordinación explícita de propietario.
- La [matriz de propiedad](FASE%206/La-Mesa/docs/colaboracion/Matriz-Propiedad-Archivos-La-Mesa.md) define archivos existentes/propuestos. No crear una implementación paralela de ReservaService ni modificar componente ajeno sin identificar/coordinar el cambio.
- Cada autor prueba/documenta/corrige lo suyo. Una observación de Luis no le transfiere su implementación. Los cambios de alcance se coordinan con el equipo.
- No lanzar agentes para modificar tareas de otro integrante ni repartir aportes automáticamente sin autorización. Las guías individuales futuras deberán respetar estas reglas comunes.

## 8. Diseño y SMTP

Daniela verifica diseño oficial de Figma,17pantallas/variantes,tokens/espaciados y comparte referencias; cada autor sigue siendo responsable de su UI. El PDF corregido es complementario. No afirmar que este agente accedió a Figma sin comprobarlo y no rediseñar identidad visual.

Proveedor SMTP se elige en B14 de Daniela; no contratar servicios pagos sin autorización. Preparar contratos independientes del proveedor y conservar recuperación local; esa decisión pendiente no bloquea otras tareas. No pedir credenciales del compañero para ejecutar pruebas propias.

## 9. Pruebas obligatorias y ejecución

Usar el entorno propio y MySQL de integración aislado3326, no la base operativa. Desde la aplicación, con .env válido y Docker disponible:

    powershell -NoProfile -ExecutionPolicy Bypass -File scripts/probar.ps1

El script activa pruebas reales y ejecuta Wrapper clean verify. Las45 aprobadas del4/12 son evidencia histórica; no afirmar que se ejecutaron en el turno actual sin hacerlo. Explicar fallos/omisiones y no cambiar assertions para ocultarlos. No H2 ni sustituto que borre las garantías MySQL.

Añadir casos positivos/negativos y pruebas de permiso/propiedad/CSRF/validación para cada funcionalidad. Luis B04 verifica dos solicitudes concurrentes por HTTP además de las pruebas SQL existentes. Los flujos T1–T11 requieren integración real; una tabla o una prueba de trigger no los aprueba.

Para UI usar el guion existente y herramientas indicadas en la guía, backend IT18082 y .local-mail privado. No confundir45checks UI con45casos Java ni overflow con accesibilidad completa. Mantener evidencias sanitizadas, versión y entorno.

No ejecutar scripts contra una copia sin su configuración para cambiar claves de un volumen existente. No eliminar/recrear contenedores ajenos para obtener un entorno limpio. Si no puede verificarse un criterio, declararlo y continuar trabajo independiente autorizado.

## 10. Git y publicaciones

Identificar Bxx, propietario y rama activa antes de editar. Crear las HU desde dev actualizada, con los nombres de la matriz. Flujo: hu-x_descripcion → dev → main. dev recibe progresivamente los PR revisados; main conserva la línea base hasta un único PR final del conjunto terminado, integrado, probado y documentado. Solo una entrega parcial solicitada por el instructor permite adelantar una publicación.

Cada PR requiere aprobación de otro integrante, con revisión distribuida entre los tres. Usar Merge commits, identidad propia y Conventional Commits en inglés; documentación en español. Cada autor corrige su módulo y coordina conflictos con los propietarios afectados. No force push, reescritura del historial, autoaprobación ni contribuciones ficticias. dev permanece; borrar una HU solo tras integración comprobada y autorización.

Staging exclusivamente de rutas de la tarea; no git add general de la aplicación, git add . ni git add -A. Revisar el índice completo antes del commit. Comandos, dependencias y publicación se centralizan en la [guía colaborativa](FASE%206/La-Mesa/docs/colaboracion/Guia-Trabajo-Colaborativo-La-Mesa.md).

B03/B04 se integran preferentemente por separado solo si B03 demuestra seguridad completa por sí misma; si necesita B04 para ser segura, integrar el conjunto revisado y probado. No publicar un flujo inseguro.

No ejecutar staging, commits, push, merges, creación de ramas, PR o modificaciones remotas fuera del alcance autorizado por el responsable. Una guía no constituye autorización. Las protecciones GitHub competen al propietario; no exigir checks CI inexistentes.

## 11. Definition of Done

Una funcionalidad solo está terminada si:
1. Cumple criterios oficiales y alcance aprobado, no solo existe una clase/ruta/pantalla.
2. Integra frontend/backend y MySQL cuando corresponda.
3. Valida datos en servidor,autenticación,permisos y propiedad.
4. Maneja conflictos/errores sin revelar detalles; atomicidad y estados correctos.
5. Incluye casos positivos/negativos,automatizados ejecutados y regresión conservada.
6. Cumple referencias visuales,responsive/accesibilidad aplicables con evidencia y límites.
7. No publica secretos y documenta configuración/uso/pruebas.
8. Tiene commits reales del autor y PR revisado por otro integrante.
9. Satisface los [criterios particulares B01–B17](FASE%206/La-Mesa/docs/colaboracion/Matriz-Propiedad-Archivos-La-Mesa.md#8-criterios-particulares-b01b17).

Si falta un punto, reportar parcial/pendiente,no terminado. La aprobación humana de los contratos no sustituye pruebas de implementación.

## 12. Autorizaciones y comunicación

Registrar alcance,propietario,archivos,motivo,dependencias,pruebas y conformidad/delegación antes de cambiar un componente ajeno. Reutilizar una autorización ya establecida para ese mismo alcance; no repetir preguntas contestadas en el contexto.

Preservar cambios pendientes,reportar bloqueos reales y no inventar acciones/resultados. No mandar mensajes a terceros ni modificar recursos externos por iniciativa del agente. No distribuir trabajo de otra persona sin aprobación.

La aceptación de los contratos y la propiedad de componentes debe quedar registrada por el equipo; no declarar que ya firmaron ni usar silencio como aceptación. La fecha académica se confirma con el instructor.

Estas instrucciones orientan el trabajo autorizado en el repositorio. No modifican permisos GitHub ni autorizan publicar por sí solas. Los contratos propuestos mantienen su estado de conformidad indicado; esta documentación no acredita implementación Java, SQL ni nuevas pruebas de producto.


## Privacidad documental

La planificación de cargas, estimaciones, porcentajes y justificaciones de esfuerzo es privada y se conserva fuera del repositorio. No incluirla en archivos versionados, títulos o cuerpos de commits, Pull Requests, issues ni otros recursos de GitHub. Antes de publicar, revisar también el contenido preparado en Git. Esta regla no altera autorías, contribuciones verificables, historial ni requisitos académicos exigidos por el instructor.

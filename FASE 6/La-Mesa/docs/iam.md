# IAM de La Mesa

El módulo usa Spring Security y el esquema MySQL existente. No incorpora proveedores IAM externos ni algoritmos criptográficos propios.

## Componentes

| Componente | Función |
| --- | --- |
| IamConfig / UsuariosDetailsService | SecurityFilterChain, proveedor DaoAuthenticationProvider y carga JDBC de identidad |
| UsuarioRepository / Cuenta / UsuarioAutenticado | Usuario, rol único y permisos ordenados desde las tablas; principal de sesión |
| SeguridadCuentaService | Intentos, bloqueo temporal y reinicio tras login válido |
| VigenciaSesionFilter / SesionesService | Revalidación del estado y permisos; caducidad de sesiones afectadas |
| AuthService / AuthController | Registro CLIENTE, normalización, formularios y recuperación secuencial |
| PoliticaContrasena / DTO | Validación Java, complejidad, confirmación y límite UTF-8 |
| RecuperacionService / CorreoRecuperacionService | Códigos, HMAC, expiración, límites, entrega SMTP o local explícita |
| AuditService / PermisosService | Cambios administrativos y variable MySQL sobre la misma conexión transaccional |
| PortalController | Entradas por rol, perfil propio y administración inicial funcional |
| ErroresController / ErroresAdvice | 403, 404 y fallos sin exponer detalles internos |
| CuentasDesarrollo | Preparación optativa de tres hashes ficticios, solo con mysql+dev y sin prod |

La clase SeguridadConfig mantiene el cierre de rutas para el perfil de diagnóstico sin-bd. No compite con IamConfig, que solo se activa con mysql.

## Autenticación y sesiones

Correo normalizado en minúscula, contraseña BCrypt con coste 12. El proveedor mantiene oculta la distinción usuario inexistente y verifica contraseña antes del estado de cuenta para reducir diferencias temporales entre cuentas activas, inactivas o bloqueadas. La respuesta visible es neutral.

Cinco intentos fallidos bloquean quince minutos. Tras expirar, el primer fallo inicia un nuevo contador. Un login válido reinicia el contador y el bloqueo. Estos valores se configuran con `la-mesa.iam.intentos` y `la-mesa.iam.bloqueo-minutos`.

Spring Security migra la sesión tras autenticación; máximo tres sesiones concurrentes por usuario en esta instancia. Cookies HttpOnly y SameSite=Lax; Secure=true en perfil prod/HTTPS. Logout solo actúa mediante POST con CSRF. El tiempo de sesión es treinta minutos.

Las autoridades incluyen el rol y los permisos reales de roles_permisos. No se concede automáticamente todo al administrador: también debe conservar GESTIONAR_USUARIOS_ROLES. Las operaciones administrativas exigen rol y permiso tanto en rutas como en servicios.

Cada petición autenticada consulta el estado y una huella SHA-256 de correo, hash de contraseña, rol y permisos. Una diferencia o un bloqueo invalida la sesión; una caída de BD impide continuar con 503. Los servicios administrativos también marcan las sesiones afectadas como vencidas. Esto hace efectivos cambios desde la aplicación y desde Workbench en la siguiente petición.

## Registro, perfil y propiedad

El registro público acepta solo nombre, teléfono, correo y dos contraseñas; el rol CLIENTE se obtiene dentro del INSERT. El binder permite únicamente esos campos. UNIQUE de MySQL resuelve las carreras y se traduce a errores junto al correo/teléfono.

`/mi-perfil` toma el ID exclusivamente del principal autenticado. `/cliente/reservas/{id}` es una consulta mínima de propiedad para validar aislamiento: SQL filtra simultáneamente reserva e identidad autenticada y devuelve 404 para reservas ajenas. No constituye el módulo completo de reservas.

## Política de contraseña

Mínimo ocho caracteres Unicode, mayúscula, minúscula, número y símbolo; confirmación exacta. Máximo **72 bytes UTF-8**, además de límites HTML. No hay truncamiento ni normalización de la contraseña. JavaScript muestra checklist, medidor y opción Mostrar/Ocultar; Java vuelve a validar. Las contraseñas no se rellenan de nuevo en formularios con errores.

## Recuperación

Rutas: `/recuperar` → `/recuperar/codigo` → `/recuperar/nueva` → `/recuperar/listo` → `/login`.

SecureRandom genera seis dígitos, conservando ceros iniciales. El código se almacena como HMAC-SHA256 con RECOVERY_SECRET independiente, nunca como texto en MySQL. Se usan dominios distintos para código, correo, origen y concesión. El correo canónico de la cuenta evita eludir límites mediante variantes equivalentes según la collation académica.

El identificador de proceso y la concesión aleatoria de 256 bits se mantienen en la sesión del navegador; la concesión también se protege en BD. Verificar consume la posibilidad de volver a usar el código; completar consume la concesión y todos los procesos de esa cuenta, cambia el hash e invalida sesiones. Se bloquea la fila al verificar/completar para evitar carreras.

| Parámetro | Valor inicial |
| --- | --- |
| recuperacion-minutos | 15, coherente con la captura de verificación del PDF |
| recuperacion-intentos | 5 |
| recuperacion-espera-segundos | 60 entre solicitudes por cuenta |
| recuperacion-solicitudes-hora | 5 por cuenta |
| recuperacion-origen-hora | 20 por dirección de origen |

Estos nombres llevan el prefijo `la-mesa.iam.`. Los límites no fijados académicamente son decisiones configurables. Los bloqueos persistidos serializan solicitudes y los contadores incluyen procesos usados o expirados dentro de la hora. Se toma el origen de la conexión; no se confía en X-Forwarded-For arbitrario.

## Correo y desarrollo

Spring Boot Mail usa SMTP_HOST, SMTP_PORT, SMTP_USER, SMTP_PASSWORD, SMTP_FROM, SMTP_AUTH y SMTP_STARTTLS. No se verificó un SMTP externo porque no se proporcionaron credenciales.

Con `mysql,dev`, MAIL_MODE=local escribe una representación `.eml` en `.local-mail/`, excluida de Git y fuera del árbol estático. Es un buzón de prueba local: contiene el código porque representa el correo recibido, no es almacenamiento de códigos en BD ni correo real enviado. Se publica mediante renombrado atómico para evitar archivos incompletos. Nunca se imprime el código en logs o chat. El modo local se rechaza fuera de dev o al combinar dev con prod; prod fuerza SMTP.

El resultado se registra como LOCAL, ENVIADA o FALLIDA. La entrega es asíncrona mediante una cola limitada; no altera la respuesta neutral sobre existencia de cuentas. Revisar fallos de entrega localmente sin revelar detalles al visitante.

DEMO_ACCOUNTS_ENABLED=true y perfil mysql,dev preparan admin@restaurante.test, recepcion@restaurante.test y ana.torres@correo.test con las variables privadas DEMO_ADMIN_PASSWORD, DEMO_RECEPCION_PASSWORD y DEMO_CLIENTE_PASSWORD. Solo se actualiza si el hash coincide exactamente con el marcador ficticio original. Un hash real nunca se sobrescribe al reiniciar. Las claves están en `.env`, no en el código ni en este documento.

## Interfaces y límites visuales

Se inspeccionaron las capturas Desktop/Mobile/Tablet del PDF para inicio, login, registro, recuperación y variantes. Se usaron fragmentos Thymeleaf, variables CSS y controles de 48 px. El emblema PNG se obtuvo renderizando la zona del logo del PDF: no es un logo inventado. Arial es una sustitución provisional al no disponer del archivo de tipografía/tokens de Figma; los colores se aproximaron visualmente a las capturas. Los bordes de entrada se reforzaron por contraste.

La verificación usa un solo campo accesible para seis dígitos en lugar de seis campos independientes. Los accesos de demostración del mockup se omiten porque no son autenticación real. El inicio muestra una ilustración explícita, sin simular disponibilidad. Los tres paneles son entradas parciales, sin indicadores ni reservas inventadas. Usuarios, permisos y auditoría iniciales sí consultan y modifican datos reales autorizados; sus vistas no certifican todavía la reproducción completa de las pantallas administrativas finales.

No se declara fidelidad completa a Figma ni conformidad WCAG total. Los resultados de navegador, seguridad y anchos se registran en `pruebas.md`.

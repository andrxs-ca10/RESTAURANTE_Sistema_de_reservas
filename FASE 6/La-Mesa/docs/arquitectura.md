# Arquitectura actual

Monolito modular MVC: Java 25, Spring Boot 4.2.0, Spring Security, Thymeleaf y JDBC/JdbcTemplate. No hay ORM, microservicios ni backend Node.js. La [compatibilidad oficial de Boot](https://docs.spring.io/spring-boot/system-requirements.html) y las versiones se verificaron antes de la implementación; la evidencia efectiva es la compilación/pruebas con Java 25.

## Componentes

```mermaid
flowchart TD
    N[Navegador: HTML, CSS y JavaScript] --> S[Spring Security: sesión, CSRF y RBAC]
    S --> C[Controladores MVC y Thymeleaf]
    C --> A[Servicios IAM y autorización de operaciones]
    A --> R[Repositorios JDBC y transacciones]
    R --> M[MySQL 8.4: tablas, rutinas y triggers]
    A --> U[Registro y revalidación de sesiones]
    A --> K[Recuperación HMAC y límites persistidos]
    K --> E[Cola de correo]
    E --> L[Buzón local exclusivo de dev]
    E --> T[SMTP configurado por entorno]
    D[Compose e instalador separado] --> M
```

Controladores: HTTP, validación contextual y vistas. Servicios: identidad, casos de uso, permisos y transacciones. Repositorios: consultas preparadas. DTO/validation: entradas y política. security: proveedor preconstruido, filtros y sesiones. config: reloj, correo y preparación exclusiva de desarrollo. exception: errores sin detalles internos.

Las lecturas reutilizadas de identidad se centralizan en UsuarioRepository. Las escrituras JDBC de IAM se agrupan con sus bloqueos y transacciones en servicios pequeños; esta decisión mantiene visible el orden de las operaciones para la sustentación y evita crear una clase por sentencia. Al ampliar los módulos se extraerán consultas reutilizadas sin duplicar reglas SQL.

## Perfiles

| Perfil | Comportamiento |
| --- | --- |
| mysql | Predeterminado: BD real requerida, diagnóstico estructural e IAM |
| mysql,dev | Ejecución local; buzón de correo explícito y preparación optativa de marcadores ficticios |
| mysql,prod | Cookies Secure y SMTP; sin preparación demo ni salida local |
| sin-bd | Diagnóstico técnico aislado; sin DataSource y con rutas de negocio cerradas |

DB_URL/DB_USER/DB_PASSWORD se cargan mediante el script de entorno, no mediante lectura implícita de .env por Spring. El cargador no importa la contraseña root al backend. SQL inicial y migraciones son responsabilidad de instalación, fuera de peticiones web.

## Conexiones, tiempo y auditoría

Clock usa America/Bogota. JDBC establece esa zona y Hikari inicializa cada conexión con -05:00 y @usuario_actual=NULL. El servidor también usa -05:00; las fechas de las pruebas y los datos originales se interpretan de forma coherente.

AuditService abre/enlaza la transacción y usa ConnectionCallback sobre esa misma conexión. Establece el actor del principal, ejecuta la operación y limpia @usuario_actual en finally antes de devolver la conexión al pool. Si la limpieza no es posible, aborta la conexión. Los triggers originales registran cambios de rol/permisos; el servicio añade el cambio de estado administrativo mediante el procedimiento original.

El usuario web carece de DDL, TRIGGER y privilegios globales. La validación completa de triggers usa una cuenta instaladora dentro del contenedor. El validador de arranque comprueba lo visible para la cuenta de operación, sin aumentar sus privilegios por conveniencia.

## Seguridad de sesiones y operaciones

Las autoridades se consultan desde MySQL. Las rutas y servicios sensibles exigen permisos; la administración exige además ADMINISTRADOR. Un principal incluye ID y huella de seguridad; VigenciaSesionFilter la contrasta con BD en cada petición. Las revocaciones externas y cambios de estado/contraseña tienen efecto en la siguiente petición, además de la invalidación activa por SessionRegistry.

El registro no acepta rol. Perfil y reserva propia usan el ID autenticado; el ID de una reserva se combina en SQL con su propietario. No se confía en campos ocultos para decidir identidad.

## Diagnóstico y límites

/estado/vivo indica proceso HTTP. /estado/listo requiere contrato inicial validado y SELECT 1 actual; no es certificación de todos los módulos. La cuenta web no verifica por sí sola cuerpos completos de rutinas, índices o triggers: esos aspectos se inspeccionaron con el instalador y se complementaron con pruebas de reglas en MySQL real.

El módulo cliente completo y recepción siguen pendientes. Los paneles actuales no contienen indicadores simulados. El frontend público toma el PDF como fuente alternativa autorizada y usa recursos locales; no afirma fidelidad total a Figma. Ver iam.md, base-de-datos.md y pruebas.md para decisiones y evidencia.

## Sincronización de mesas B05

En el perfil `mysql`, `SincronizacionMesasService` se ejecuta después del verificador de BD, al cambiar de día en Bogotá y al recuperar una fecha pendiente. Delega en un repositorio JDBC que invoca el procedimiento académico, con transacción propia y exclusión entre entradas de programación. Mantiene los estados manuales y los diagnósticos existentes. El perfil `sin-bd` no activa la programación.

Funcionamiento, recuperación y resultados de pruebas en [sincronización de mesas](sincronizacion-mesas.md). La consulta de disponibilidad por intervalo conserva su procedimiento y no provoca recálculos masivos por petición.

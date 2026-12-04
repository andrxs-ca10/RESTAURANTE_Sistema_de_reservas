# Plan de desarrollo — estado actualizado

2 de diciembre de 2026 · America/Bogota · SENA ADSO 3239137, Grupo 2.

## Resultado de las etapas actuales

| Etapa | Estado real | Evidencia |
| --- | --- | --- |
| 1. Entorno/Maven | Completada y conservada | Java 25, Boot 4.2.0, Wrapper 3.9.11 |
| 2. MySQL | **Completada** | Contenedor saludable, original importado, estructura/roles/permisos, persistencia, JDBC, reglas y concurrencia real |
| 3. IAM | Núcleo funcional implementado y probado | Registro, login/logout, sesiones, RBAC, perfil, bloqueo, recuperación, auditoría y pantallas públicas; 45 pruebas Java/MySQL |
| 4. Diseño reutilizable | Base IAM implementada desde el PDF autorizado | CSS/fragmentos, logo del PDF y 45 comprobaciones de navegador; recursos/tokens Figma y auditoría visual completa pendientes |
| 5. Cliente | Pendiente del módulo completo | Existe únicamente consulta de propiedad para pruebas; faltan disponibilidad UI, plano, creación/modificación/cancelación e historial completo |
| 6. Recepción | Pendiente del módulo completo | Entrada protegida por rol/permiso, sin datos operativos inventados |
| 7. Administración | Gestión IAM inicial funcional | Usuarios, rol/estado, permisos y bitácora reales; configuración del restaurante y fidelidad completa de pantallas finales pendientes |
| 8. Notificaciones/QR | Recuperación local implementada | SMTP externo, notificaciones de reservas y QR pendientes |
| 9. Calidad | Ejecutada para alcance actual | MySQL real, seguridad, Chrome, anchos 320/390/480/768/1024/1440; auditoría WCAG y carga representativa pendientes |
| 10. Despliegue | Ejecución local documentada | Falta validación de despliegue público del sistema completo |

Etapa 2 cerrada únicamente después de importar y ejecutar pruebas en MySQL real. La integración anteriormente omitida se ejecutó. No se instaló MySQL Server en Windows ni se usó H2.

## Siguientes pasos

1. Revisar las pantallas públicas y administración IAM inicial con el equipo. Las claves locales están en .env; no compartirlas.
2. Obtener recursos/tokens y tipografía oficiales cuando haya acceso Figma; conservar el PDF como referencia mientras tanto.
3. Implementar el módulo cliente sobre los procedimientos ya probados, con autorización por recurso, transacciones y manejo de conflictos.
4. Implementar recepción y configuración autorizada del restaurante, sin añadir pagos, cocina, inventario o facturación.
5. Completar notificaciones de reserva y QR protegido, configurar SMTP real y validar entrega.
6. Ejecutar T3–T10 completos como recorridos de negocio, carga representativa <= 3 segundos y auditoría WCAG aplicable.

Los tiempos IAM adoptados están en iam.md. La captura de código indica quince minutos; otros límites son decisiones configurables. No se introdujeron penalizaciones de cancelación. V001 es independiente del SQL original y no destructiva.

En cada incremento se conserva compilación y evidencia real; una omisión no se declara aprobada. Inventario y resultados están en inventario-entrega.md y pruebas.md.

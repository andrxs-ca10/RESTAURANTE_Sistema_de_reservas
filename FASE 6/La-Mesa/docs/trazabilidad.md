# Matriz de trazabilidad inicial

Fuentes: fase 1 (§5), fase 2 (§1–3 y §5), fase 3 (casos de uso y secuencia), fase 4 corregida y SQL original, fase 5 corregida (capítulos 9–11). Revisión y límites en `analisis-fuentes.md`. La matriz de abajo conserva la especificación y etapas de destino. El estado actualizado está en la tabla siguiente; disponer de tablas no equivale a implementar los módulos operativos.

## Estado vigente y conservación de la matriz

La validación integrada de doce HU, RF01–20, 17 pantallas y T1–T11 está en [cierre B04/B17](cierre-b04-b17.md), desde dev `818fb6ef`. Las tablas inferiores conservan requisitos y evidencia histórica IAM; sus 45 pruebas y módulos pendientes no describen el árbol actual. No se cambia la definición de requisitos para ajustarla a la implementación.

## Estado histórico de implementación de la línea base

| Requisitos | Estado | Evidencia |
| --- | --- | --- |
| RF-01, RF-15, RF-16 | Registro CLIENTE y login/logout funcionales | Java/MySQL y flujo real de navegador; T1, T2 y T11 |
| RF-13, RF-14 | Roles/permisos dinámicos, estado de cuentas y auditoría inicial | Revocación e invalidación de sesión, gestión inicial y limpieza transaccional |
| RF-17 | Perfil propio y duplicados | Pruebas de identidad de sesión y UNIQUE |
| RF-20 | Recuperación completa y buzón local explícito | Correcto, incorrecto, vencido, reutilización y límites; SMTP externo pendiente |
| RF-09/RF-10 y RN de BD | Reglas SQL y concurrencia verificadas | MySQL real en contenedor aislado; aún falta UI completa de reservas |
| RF-02 a RF-12, RF-18, RF-19 | Módulos operativos completos pendientes | Solo consultas mínimas de propiedad para seguridad; sin datos simulados |
| H2/H3/H4 | Validaciones, checklist y recuperación implementados en IAM | Java/MySQL y Chrome |
| H1/H5 | Enlaces y operación local conservados; portal completo pendiente | Plano, QR y notificaciones de reservas corresponden a siguientes etapas |

Resultados actuales: 45 pruebas Java/MySQL aprobadas y 45 comprobaciones de navegador; sin omisiones en la ejecución con el entorno real. Responsive automatizado en seis anchos; WCAG completo y fidelidad Figma siguen sin certificarse.


| RF | HU | Comportamiento | RN | Pantallas | SQL / componente previsto | Etapa | Aceptación prevista |
| --- | --- | --- | --- | --- | --- | --- | --- |
| RF-01 | HU-01 | Registrar cliente | 04 | 03 | usuarios, roles; registro siempre CLIENTE | 3 | T1; datos inválidos y duplicados |
| RF-02 | HU-02 | Registrar/editar mesas | 02,03 | 13 | mesas, trg_mesas_capacidad_bu | 6 | T8; número único y capacidad |
| RF-03 | HU-03 | Consultar disponibilidad | 01,02,05 | 06,07/07B | sp_mesas_disponibles | 5 | T3/T4; mesa fuera de servicio |
| RF-04 | HU-04 | Crear reserva | 01,02,06,10 | 08 | reservas, sp_validar_reserva y triggers | 5 | T3; reserva ajena y conflicto |
| RF-05 | HU-04 | Código inmutable y estado inicial | 06 | 08/08B | secuencias_reserva, configuraciones_restaurante, trg_reserva_bi/bu | 5 | T3; unicidad y QR |
| RF-06 | HU-04 | Notificar creación | — | 05B,08 | notificaciones, v_notificaciones_cliente | 8 | T3; reintento sin duplicar |
| RF-07 | HU-05 | Panel diario por hora | 11 | 12 | v_panel_reservas | 6 | T7; orden y fecha |
| RF-08 | HU-05 | Filtrar panel por estado | 11 | 12 | v_panel_reservas con filtro | 6 | T7; filtros |
| RF-09 | HU-06 | Rechazar cruces | 01 | 08,10,12 | sp_validar_reserva; error SQLSTATE 45000 | 5,6 | T4; confirmar/reubicar |
| RF-10 | HU-06 | Validación concurrente | 01 | 08 | transacciones MySQL y bloqueo de mesa | 5,9 | Dos conexiones; solo una reserva activa |
| RF-11 | HU-07 | Cancelar y liberar horario | 07,08,10 | 09 | UPDATE estado, triggers y conservación histórica | 5 | T6; prohibir reactivación |
| RF-12 | HU-07 | Modificar con revalidación | 09,10 | 10 | trg_reserva_bu | 5 | T5; conservar código |
| RF-13 | HU-08 | Roles y permisos efectivos | 10,13 | 15,16 | usuarios.id_rol, roles, permisos, roles_permisos | 3,7 | T10; revocación en sesión existente |
| RF-14 | HU-08 | Auditoría con responsable y fecha | 12 | 17 | registros_cambio, sp_registrar_cambio, @usuario_actual | 7 | T10; misma conexión y limpieza |
| RF-15 | HU-09 | Login según rol | 13 | 02 | UserDetailsService JDBC, BCrypt, estado/bloqueo | 3 | T2; inactiva/bloqueada/clave incorrecta |
| RF-16 | HU-09 | Logout seguro | 13 | Menú,01/02 | Spring Security, POST con CSRF | 3 | T11; sesión invalidada |
| RF-17 | HU-10 | Actualizar perfil propio | 04,14 | 11 | usuarios con identidad de sesión | 3,5 | Duplicado y perfil ajeno |
| RF-18 | HU-11 | Historial propio | 08,10 | 09 | v_historial_cliente WHERE id_cliente = ? | 5 | T6; aislamiento entre clientes |
| RF-19 | HU-12 | Buscar clientes autorizado | 10,13 | 14 | usuarios, rol CLIENTE y permiso BUSCAR_CLIENTES | 6 | T9; acceso denegado |
| RF-20 | Complemento de acceso | Recuperar contraseña | 13 | 04/04B/04C/04D | Migración aditiva; SecureRandom, BCrypt, Mail | 3,8 | Vencimiento, intentos, uso único, respuesta neutral |

Los números de la columna RN son identificadores RN-xx, no cantidades. RF-20 no tiene HU independiente en la matriz original de fase 2; se integra al flujo de acceso sin inventar HU-13.

## Reglas de negocio

| Regla | Definición corregida | Evidencia futura |
| --- | --- | --- |
| RN-01 | No hay cruces entre reservas activas de la misma mesa | T4 y concurrencia MySQL |
| RN-02 | Capacidad >= comensales | T3/T8 y rechazos |
| RN-03 | Número de mesa único | T8 |
| RN-04 | Teléfono y correo únicos | T1 y duplicados |
| RN-05 | Anticipación mínima configurada | Límites temporales con Clock/Bogotá |
| RN-06 | Estado inicial PENDIENTE/CONFIRMADA según configuración | T3, ambos valores |
| RN-07 | Cancelar libera ese intervalo | T6 y nueva reserva del mismo horario |
| RN-08 | Cancelada no se reactiva directamente; historial conservado | T6 y transición rechazada |
| RN-09 | Modificar revalida disponibilidad | T5 y conflicto |
| RN-10 | Datos propios para cliente; gestión general autorizada | Dos cuentas y acceso directo a IDs ajenos |
| RN-11 | Panel refleja el estado más reciente | T7 después de cambios |
| RN-12 | Cambios de roles/permisos con autor y fecha | T10; rollback y pool |
| RN-13 | Sesión válida y rol autorizado | T2/T11 y permisos |
| RN-14 | Perfil respeta unicidad | Perfil con datos duplicados |

## Requisitos no funcionales

| RNF | Criterio oficial / implementación prevista | Estado |
| --- | --- | --- |
| 01 | Operaciones principales <= 3 segundos en condiciones normales; medir carga representativa | Pendiente |
| 02 | Estados consistentes; triggers y sincronización al cambio de día | Pendiente en MySQL |
| 03 | Autenticación, roles y permisos en servidor | IAM probado: autenticación, permisos dinámicos y sesiones |
| 04 | Integridad ante duplicados y concurrencia | Reglas y concurrencia comprobadas en MySQL real |
| 05 | Usabilidad de registro, disponibilidad y reservas | Pendiente de UI |
| 06 | Disponible durante horario operativo, salvo mantenimiento programado | Diagnóstico técnico preparado; operación pendiente |
| 07 | Capas mantenibles y pruebas focalizadas | Estructura inicial implementada |
| 08 | Navegadores modernos y móvil | IAM comprobado en 320/390/480/768/1024/1440; módulos restantes pendientes |

## Pantallas complementarias y hallazgos

01 es la entrada pública organizativa; 05 reúne el portal del cliente y 05B las notificaciones. 07B es el plano seleccionable y 08B el comprobante QR. No son nuevos módulos ni pantallas principales adicionales. Pantallas 02–04 y 15–17 se cubren en IAM/administración; 06–11 en cliente; 12–14 en recepción.

| Hallazgo | Criterio previsto | Estado |
| --- | --- | --- |
| H1 | Enlaces oficiales y despliegue reproducible | Enlaces preservados; navegación Figma no verificada |
| H2 | Errores junto a campos, formatos y límites cliente/servidor | IAM implementado y probado; restantes pantallas pendientes |
| H3 | Complejidad, confirmación, checklist y fortaleza dinámicos | Implementado y probado |
| H4 | Código de seis dígitos, incorrecto/vencido, nueva clave y retorno | Implementado y probado con correo local explícito |
| H5 | Plano, QR real protegido, notificaciones y modal de cancelación | Pendiente; sin penalizaciones inventadas |

## Infraestructura base conservada

| Elemento | Archivos | Verificación |
| --- | --- | --- |
| Build Java 25 | pom.xml, mvnw, mvnw.cmd, .mvn | Compilación, pruebas y empaquetado |
| Variables y reloj | application*.properties, TiempoConfig, .env.example | Arranque sin BD y zona |
| Diagnóstico | EsquemaRepository, ComprobacionBaseDatos, EstadoController | MySQL real, contrato y reglas probados |
| Seguridad provisional | SeguridadConfig | Denegación de rutas y POST sin CSRF |

Resultados ejecutados y omisiones se registran exclusivamente en `pruebas.md`.

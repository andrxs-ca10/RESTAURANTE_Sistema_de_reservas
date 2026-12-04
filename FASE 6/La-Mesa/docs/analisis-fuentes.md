# Análisis de fuentes y bloqueos

## Procedencia

[Repositorio oficial](https://github.com/andrxs-ca10/RESTAURANTE_Sistema_de_reservas/tree/main), revisión `c6818456810e9c31fad836a8585705fbee003637`. Copia de doce archivos en `reference/`; SHA-256 y blob Git verificados en `referencias-manifiesto.json`. No se sobrescribieron entregables ni se creó Git anidado. `reference-tree.json` conserva el índice de GitHub utilizado.

| Fuente original | Lectura realizada y conclusión |
| --- | --- |
| FASE 1, DOCX y PDF | Texto extraído. Doce HU, cinco épicas, tres actores; el problema principal es evitar cruces y centralizar reservas. HU-08 depende de HU-09. |
| FASE 2, DOCX y PDF | Texto extraído. Veinte RF, ocho RNF, catorce RN y seis restricciones; objetivo de respuesta <= 3 s. La portada contiene ficha 3239147; se mantiene 3239137 en el desarrollo conforme al prompt y fase 5, sin editar el original. |
| FASE 3, DOCX y PDF | Texto y revisión visual de casos de uso, clases y secuencia de creación. Autenticar antes de autorizar; creación revalida disponibilidad dentro de transacción. La explicación de clases admite múltiples roles, corregido por fase 4. La revisión visual completa de diagramas de actividades/estados sigue pendiente. |
| FASE 4, DOCX y PDF corregidos | Texto extraído y revisión visual del MER y parte del diccionario. Un rol por usuario, N:M rol-permiso, usuarios inactivos, mesas fuera de servicio, notificación 0..1 y configuración de fila única. El documento describe nueve tablas; el SQL añade secuencias_reserva y contiene diez. |
| FASE 4, SQL corregido | Leído completo. Define 10 tablas, 5 procedimientos, 16 triggers y 5 vistas. Es el contrato de persistencia. No ejecutado ni certificado en MySQL real. |
| FASE 5, PDF corregido de 58 páginas | Texto completo extraído: 17 fichas, variantes, validaciones, trazabilidad y T1–T11. Inspección visual de inicio Desktop/Mobile/Tablet. No se han inspeccionado visualmente todas sus capturas. |
| FASE 5, README | Leído; confirma enlaces oficiales del diseño y prototipo. |

## SQL: decisiones que condicionan la implementación

- Instalación únicamente en un esquema nuevo llamado `reservas_restaurante`. Contiene `CREATE DATABASE` sin borrado previo. No ejecutar de nuevo sobre una instalación existente, ni usar opciones para ignorar errores.
- MySQL >= 8.0.16, InnoDB, utf8mb4 y collation utf8mb4_0900_ai_ci; los CHECK requieren una versión que los aplique.
- `sp_validar_reserva` bloquea la mesa `FOR UPDATE`, lee conflictos actuales con `FOR SHARE`, valida cliente activo con rol CLIENTE, capacidad, horario y anticipación. Debe comprobarse realmente con dos conexiones concurrentes; lectura estática no demuestra que todas las combinaciones de triggers sean válidas en MySQL.
- `trg_reserva_bi` asigna estado configurable y código a partir de secuencia. `trg_reserva_bu` impide cambiar código/ID, reactivar canceladas o modificar datos de reservas terminadas; revalida cambios. Intervalos contiguos están permitidos.
- Activas significa PENDIENTE o CONFIRMADA. Mesas INACTIVA/MANTENIMIENTO no reciben reservas. OCUPADA/RESERVADA son estados operativos; disponibilidad depende de fecha e intervalo.
- `sp_actualizar_estado_mesa` y `sp_sincronizar_estados_mesas` recalculan el resumen del día y conservan OCUPADA/INACTIVA/MANTENIMIENTO. La aplicación deberá ejecutar la sincronización en el momento previsto y probarla.
- `trg_reserva_bd` impide borrado físico. Cancelar conserva historia y libera disponibilidad; RN-05 es anticipación mínima, no una penalización de cancelación.
- Auditoría de cambios de rol, catálogos y asignaciones: `sp_registrar_cambio` exige `@usuario_actual` asociado a responsable existente ACTIVO. Limpiar esa variable en la conexión transaccional antes de devolverla al pool.
- Vistas personales exponen id_cliente para que el backend filtre por identidad autenticada. Las vistas no aíslan usuarios por sí mismas. No entregar credenciales SQL al navegador.
- El SQL contiene nueve permisos y asignaciones por rol; deben autorizar operaciones realmente, sin conceder automáticamente todo a ADMINISTRADOR mediante una excepción codificada que ignore revocaciones.
- Ocho usuarios de prueba tienen marcadores de hash ficticios; no son contraseñas válidas. El ejemplo de auditoría cambia a Pedro al rol de recepción. No reemplazar hashes válidos al preparar desarrollo.
- La única notificación por reserva se actualiza en reintentos. El SQL no tiene campos de lectura de bandeja ni tabla de recuperación de contraseñas; evaluar migraciones aditivas en sus etapas.

Los valores iniciales son 60 minutos de anticipación, 11:00–22:00 y estado PENDIENTE; se consultarán en BD, no deben duplicarse como política fija en Java.

## Figma y alcance visual

[Diseño oficial](https://www.figma.com/design/9tGeDbUiONlMmT0u7ZmVQb/Fase-5---Sistema-de-Reservas-de-Restaurante?node-id=91-4461).

[Prototipo oficial](https://www.figma.com/proto/9tGeDbUiONlMmT0u7ZmVQb/Fase-5---Sistema-de-Reservas-de-Restaurante?node-id=4-2&page-id=0%3A1&starting-point-node-id=4%3A2).

Las llamadas `create_session` y `get_design_context` al archivo oficial fueron rechazadas con «Looks like you don't have edit access to this file». No se obtuvieron nodos, variables, componentes, tipografías ni recursos descargables del archivo. No se recorrió el prototipo ni se verificó la afirmación de navegabilidad del equipo. Antes de etapa 4 se necesita acceso para la cuenta conectada o exportaciones oficiales de recursos y especificaciones. No hay estilos definitivos ni afirmación de fidelidad en esta entrega.

El PDF muestra tonos café/rojizo y variantes Desktop, Mobile y Tablet, pero no permite inferir con certeza todos los valores de tokens o archivos del logo. Se conservará como referencia hasta consultar el original. Su texto deja navegación pendiente; el prompt actual afirma que el equipo ya la confirmó. Se preservan ambos hechos sin presentar la confirmación del equipo como una prueba ejecutada aquí.

## Actualización de etapas 2 y 3

Se inició Docker Desktop y se importó el original sin alterarlo en MySQL 8.4.13. Etapa 2 validada; el bloqueo inicial de servidor/credenciales está resuelto. No hubo incompatibilidad del SQL original. Ver docker.md y base-de-datos.md.

El usuario autorizó el PDF como alternativa visual. Se inspeccionaron capturas Desktop/Mobile/Tablet de login, registro y recuperación (páginas 8–13), inicio y variantes (42–43), además de capturas reales del navegador. El logo se renderizó de la zona del emblema del PDF. No se obtuvo acceso a tokens/tipografías de Figma ni se certificó fidelidad completa.


## Entorno y limitaciones de la primera ejecución (histórico)

Java/javac 25.0.4.1 y Git 2.53.0.windows.1 disponibles. `mvn` no está en PATH; se preparó Wrapper 3.9.11. Se encontró cliente MySQL 8.0.45 bajo MySQL Workbench 8.0; ese dato no prueba versión o disponibilidad del servidor. No se detectó servicio/proceso MySQL ni listener local 3306 durante la inspección. No había variables DB_URL, DB_USER o DB_PASSWORD configuradas. Docker CLI está instalado, pero su motor no estaba disponible.

El acceso de red del shell requirió escalación para descargar referencias y dependencias; esas operaciones autorizadas se completaron. No hubo rechazo de la revisión automática. No se solicitaron contraseñas visibles ni se guardaron secretos. No se instaló un servidor ni se modificaron conexiones de Workbench.

Se extrajo texto con pypdf y OOXML; para la inspección parcial se usó pypdfium2 porque los lanzadores Poppler del entorno no tenían los ejecutables de renderizado disponibles. Los resultados intermedios están en `tmp/`, excluido de Git.

# B06 — Gestión de mesas (HU02)

Este documento describe los componentes propios de B06. No reemplaza los requisitos oficiales ni modifica los contratos colaborativos.

## Alcance implementado

- `GET /recepcion/mesas`: lista el catálogo y presenta el formulario de alta.
- `POST /recepcion/mesas`: valida y registra número, capacidad y ubicación; MySQL asigna el estado inicial.
- `GET /recepcion/mesas/{id}/editar` y `POST /recepcion/mesas/{id}/editar`: cargan y guardan los campos editables.
- El controlador limita el binding a los campos del formulario. El servicio valida los DTO, exige rol de recepción o administración junto con `GESTIONAR_MESAS` y delimita cada escritura con una transacción.
- El repositorio usa `JdbcTemplate` con parámetros. El alta recupera la clave generada y vuelve a consultar por ese ID.

## Integridad y concurrencia

La restricción `uq_mesas_numero` del SQL original sigue siendo la autoridad para evitar números duplicados. El servicio traduce los conflictos de alta y edición a un error de campo sin exponer mensajes JDBC. Las pruebas MySQL de concurrencia envían altas simultáneas para un número ya ocupado y compiten con dos ediciones que intentan tomar un mismo número libre; la segunda carrera comprueba que solo una modificación se confirma.

La edición bloquea la fila de mesa con `SELECT ... FOR UPDATE`. El trigger original rechaza reducir la capacidad por debajo de una reserva activa futura; el procedimiento de validación de reservas bloquea esa misma mesa antes de aceptar una reserva. La prueba de carrera B06 mantiene el bloqueo de edición mientras inicia la inserción de una reserva y comprueba que MySQL la rechaza tras la reducción. La prueba de edición con una reserva ya activa también verifica que la capacidad no cambie.

No se altera ni se duplica la lógica de reserva o los triggers SQL. Las pruebas concurrentes reutilizan mesas de la base de integración y restauran sus números y capacidad al terminar. No requieren `DELETE`, elevación del usuario web ni cambios de permisos.

## Validación y accesibilidad

Los formularios validan números y capacidades positivos, ubicación obligatoria de hasta 50 caracteres y estados manuales admitidos. `RESERVADA` se muestra como estado derivado y no se puede asignar en el formulario.

Los mensajes de validación quedan identificados y se asocian al control mediante `aria-describedby`; `aria-invalid` refleja los errores del servidor. El enlace de edición conserva una altura mínima de 48 px. La hoja propia adapta formularios a una columna en móvil y mantiene la tabla dentro de un contenedor con desplazamiento horizontal cuando hace falta.

Los estilos son una adaptación provisional de B06. No hay comparación aprobada con Figma ni evidencia que certifique que corresponden al diseño oficial de la pantalla 13.

## Seguridad y coordinación pendiente

CSRF permanece activo en los POST. El acceso de cliente está rechazado por las reglas del controlador y el servicio. La autorización global aún requiere integración: `IamConfig` aplica su permiso de `/recepcion/**` además de `GESTIONAR_MESAS`. Por eso la seguridad de la ruta no se declara completa hasta coordinar la regla compartida; `IamConfig.java` no forma parte de esta entrega B06.

`MesaVista.estado` se mantiene como `String` mientras se coordina el tipo compartido `EstadoMesa`. No se crea una definición alternativa.

## Pruebas

El conjunto Java de B06 incluye pruebas unitarias de servicio/repositorio e integración MockMvc/MySQL para persistencia, validaciones, CSRF, permiso, duplicados y reserva activa. `GestionMesasConcurrenciaMysqlTest` añade carreras reales contra MySQL para número duplicado en altas, número duplicado en ediciones y reducción de capacidad frente a inserción concurrente de reserva.

La ejecución de toda la suite y la verificación en navegador deben apuntar al entorno de integración: MySQL `127.0.0.1:3326`, aplicación `127.0.0.1:18082`, Java 25 y el perfil `mysql,dev`. El comando de regresión del proyecto es:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/probar.ps1
```

El guion general de navegador es `scripts/pruebas-ui.cjs`; no se modifica para B06 porque los scripts compartidos requieren coordinación. El resultado visual de B06 debe registrarse aparte y no sustituye la comparación pendiente con el diseño oficial.

## Estado de entrega

B06 permanece parcial hasta integrar la autorización global y completar la revisión coordinada. Las pruebas no certifican los flujos de aceptación T8 en navegador por sí solas.

## Verificación ejecutada

- `scripts/probar.ps1`, en Java 25.0.5.8, Maven Wrapper 3.9.11 y MySQL de integración en el puerto 3326: 150 pruebas, 0 fallos, 0 errores y 0 omitidas. Las cuatro clases B06 reportaron 32 pruebas aprobadas (17 MockMvc/MySQL, 3 concurrencia MySQL, 3 repositorio y 9 servicio).
- Guion general `scripts/pruebas-ui.cjs` en Chrome contra la aplicación IT en el puerto 18082: 45 comprobaciones visuales y flujo completo aprobado; 0 errores JavaScript.
- Verificación de B06 en Chrome: seis combinaciones de lista/edición y móvil (390 px), tableta (768 px) y escritorio (1440 px). El ancho del documento coincidió con el viewport, los formularios se mostraron en una columna en móvil y dos en tableta/escritorio, no se detectaron controles sin etiqueta ni menores de 48 px, y los POST incluyeron CSRF. También pasaron en navegador el rechazo de número duplicado, el rechazo de estado manual inválido y la edición válida con PRG.

Estas comprobaciones cubren los anchos indicados y los casos ejercitados; no equivalen a una auditoría completa WCAG, a la comparación con el diseño Figma oficial ni a la ejecución integral de T8. La base IT conserva datos sintéticos de pruebas previas; no se borraron filas ni historial.

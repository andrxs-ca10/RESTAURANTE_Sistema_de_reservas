# Sincronización automática de estados de mesas — B05

## Alcance y componentes

La sincronización mantiene el resumen operativo del día mediante el procedimiento académico `sp_sincronizar_estados_mesas()`, sin modificar su SQL ni sus triggers. El procedimiento recalcula únicamente `LIBRE` y `RESERVADA`; conserva `OCUPADA`, `INACTIVA` y `MANTENIMIENTO`. La disponibilidad de un intervalo futuro continúa correspondiendo a `sp_mesas_disponibles`.

- `SincronizacionMesasConfig` habilita la programación únicamente con el perfil `mysql`.
- `SincronizacionMesasService` coordina el arranque, cambio de fecha y recuperación mediante el `Clock` de `TiempoConfig`, interpretado en `America/Bogota`.
- `SincronizacionMesasRepository` ejecuta exclusivamente el CALL mediante `JdbcTemplate`.

La entrada compartida `SincronizacionMesasService.sincronizar(): void` respeta el mismo control de arranque, pendiente diario y exclusión. Una llamada repetida no fuerza recálculos del día ya completado.

No incorpora tablas, EVENT MySQL, endpoints, otro motor de estados ni dependencias nuevas. Los contratos compartidos y los demás módulos conservan sus propietarios.

## Ejecución y transacción

1. El runner de B05 tiene orden 10: se ejecuta después de `ComprobacionBaseDatos` (orden 0) y antes de la preparación optativa de cuentas de desarrollo (orden 20).
2. Al arrancar solicita el recálculo. El planificador no ejecuta escrituras antes de ese runner.
3. Cada día a las **00:00 America/Bogota**, el cron solicita el recálculo de la nueva fecha.
4. Una revisión con demora inicial y demora entre ejecuciones de **60 segundos** recupera una fecha pendiente; una fecha ya completada no vuelve a ejecutar el CALL en cada revisión.
5. Una exclusión atómica compartida por las tres entradas evita ejecuciones superpuestas en esta instancia de aplicación.

Cada intento tiene una transacción propia `REQUIRES_NEW`, con límite de cinco segundos. La fecha se considera completada únicamente después de que la transacción confirme. Si el intento cruza medianoche, la siguiente revisión detecta la nueva fecha. Tras reiniciar siempre se recalcula el día actual: no se necesita mantener una cola de fechas antiguas ni estado adicional en la BD.

La programación usa la zona explícita de Bogotá. Las conexiones mantienen el `-05:00` ya configurado; el procedimiento obtiene la fecha de MySQL. No se agregan recálculos a peticiones GET.

## Fallos y diagnósticos

Un fallo JDBC o transaccional mantiene pendiente la sincronización y genera un aviso técnico genérico, sin excepción, causa SQL, URL ni credenciales. El siguiente intento conserva la exclusión y reintenta solo lo pendiente. Un fallo de commit tampoco se registra como éxito.

Se conserva la política existente: si la comprobación inicial de BD falla, el arranque falla con su diagnóstico seguro. Si la BD fue verificada pero el recálculo falla temporalmente, B05 queda pendiente y se recupera por su programación. El perfil `sin-bd` no registra estos componentes ni sus tareas. `/estado/vivo` y `/estado/listo` conservan su significado actual; el segundo verifica BD, no certifica por sí solo un recálculo exitoso.

La exclusión es por instancia, acorde con la ejecución actual. Un despliegue con varias instancias requiere coordinar su programación antes de habilitarlo; no se introduce infraestructura distribuida en B05.

## Pruebas y reproducción

Desde la carpeta de la aplicación, con JDK 25 y Maven Wrapper:

```powershell
.\mvnw.cmd -B '-Dtest=SincronizacionMesasServiceTest,SincronizacionMesasConfigTest,ArranqueSinBaseDatosTest' test
```

Son 13 pruebas nuevas de servicio/programación y cinco existentes de diagnóstico. El reloj controlable comprueba medianoche de Bogotá, medianoche UTC y una llamada que cruza de fecha, sin esperar al horario real. Los fallos JDBC, de apertura y de commit se simulan exclusivamente en pruebas; también se verifica exclusión entre hilos y ausencia de detalles sensibles en los logs.

`SincronizacionMesasMysqlTest` añade cuatro pruebas contra MySQL real: orden de arranque después de la comprobación de BD, preservación de estados manuales, idempotencia y reserva confirmada del día compatible con otro intervalo disponible. Exige `LA_MESA_MYSQL_IT=true` y una `DB_URL` de integración en `127.0.0.1:3326/reservas_restaurante`. Sus fixtures se revierten mediante transacciones; el reloj SQL utilizado en un caso se limita a esa conexión y se restaura en `finally`.

La regresión completa se ejecuta con el [procedimiento de pruebas](pruebas.md) y el script existente `scripts/probar.ps1`, únicamente en una instalación con entorno privado válido y base de integración aislada. Sus nombres y puertos son fijos: no ejecutarlo sobre un clon sin `.env` ni regenerar claves sobre volúmenes existentes. La configuración de otro integrante no se comparte.

## Verificación realizada

7 de diciembre de 2026: **62 pruebas aprobadas, cero fallos, errores u omisiones**, incluidas las 45 existentes y las 17 nuevas de B05. Se utilizó un MySQL 8.4 exclusivo de pruebas, sin trasladar el `.env` previo ni conectar los tests a la base operativa. Las cuatro pruebas MySQL se repitieron satisfactoriamente después de reforzar su barrera de aislamiento y la verificación del orden de arranque.

La primera ejecución de `clean verify` aprobó las 62 pruebas, pero el empaquetado offline encontró una dependencia de plugin ausente en la caché. Se completó la resolución de las versiones existentes y `verify -DskipTests` terminó con **BUILD SUCCESS**, sin modificar `pom.xml`; esa segunda operación no representa otra ejecución de las pruebas.

B05 requiere revisión y publicación del código antes de integrarse. No añadir estos cambios mediante push a un PR exclusivamente documental que continúe abierto. Esta implementación no completa HU-03 ni incorpora B01/B04. No se afirma conformidad de otros integrantes con contratos pendientes.

# B16 — Medición de rendimiento y operación

## Alcance medido

La prueba `B16RendimientoMysqlTest` levanta el servidor HTTP real de Spring Boot en un puerto aleatorio y se ejecuta únicamente con el MySQL IT (`127.0.0.1:3326`). Inicia sesión como administrador mediante el formulario real y CSRF; no registra contraseñas, cookies ni datos personales en la salida.

El flujo medido es `GET /disponibilidad/resultados` con fecha de tres días adelante, intervalo 16:00–17:00 y dos personas, validado por MySQL y `sp_mesas_disponibles`. Hace cinco calentamientos, 30 solicitudes secuenciales y una ráfaga concurrente de 10 solicitudes. Cada respuesta debe ser HTTP 200 y menor a 3 segundos. También comprueba `/estado/listo`, el límite Hikari de cinco conexiones y que no se exceda ese máximo observado.

La segunda medición ejecuta `sp_sincronizar_estados_mesas` mediante el repositorio B05 ya existente, mide su duración y compara los estados persistidos de las mesas inmediatamente antes y después. No cambia el SQL ni crea una sincronización alternativa.

## Condiciones y resultados

Ejecución del 9 de diciembre de 2026: Windows 11 Pro, 4 procesadores lógicos, 11.9 GB de RAM; Java 25.0.5, Maven Wrapper, MySQL 8.4 en Docker y aplicación con servidor HTTP embebido. Carga: cinco solicitudes de calentamiento, 30 secuenciales y 10 concurrentes.

Resultado de la última ejecución completa de `scripts/probar.ps1` (`clean verify`):

| Medición | Resultado | Criterio |
|---|---:|---:|
| Disponibilidad, 30 secuenciales | p95 56 ms; máximo 58 ms | < 3000 ms |
| Disponibilidad, 10 concurrentes | p95 y máximo 344 ms | < 3000 ms |
| Sincronización de estados | 8 ms para 36 mesas | < 3000 ms |
| Hikari | máximo 5; timeout de adquisición 5 s; pico activo observado 3; pico de espera observado 9 | sin respuestas fallidas; límite activo ≤ 5 |
| `/estado/listo` | HTTP 200 | MySQL respondió al diagnóstico |
| Regresión Java completa | 120 aprobadas; 0 fallidas; 0 omitidas | `BUILD SUCCESS` |

La medición de espera es el máximo observado por sondeo durante la ráfaga; no es un percentil de espera ni una garantía de capacidad de producción. Todas las solicitudes medidas finalizaron bajo el umbral. La prueba de sincronización observó el mismo conjunto de estados persistidos antes y después. Esto acredita estabilidad/idempotencia en la ejecución aislada, no persistencia después de un reinicio ni disponibilidad mensual.

## Cambios y límites

No se ajustaron valores de Hikari ni archivos de infraestructura: el máximo de cinco conexiones y el timeout de cinco segundos ya estaban configurados. Las mediciones no mostraron una causa que justifique cambiarlos, y la configuración pertenece a coordinación con Luis.

RNF-01 queda parcialmente cubierto: se midió consulta de disponibilidad, no todas las operaciones principales. RNF-02 cuenta con una medición de sincronización además de las pruebas B05 ya ejecutadas en la suite. RNF-06 no se declara cumplido: un diagnóstico local HTTP 200 no demuestra disponibilidad durante todo el horario operativo ni un SLA de producción.

Esta rama parte de `dev` y no integra B03, B06 ni B07. La prueba no afirma rendimiento de creación/confirmación de reservas, administración de mesas ni recepción. Esos flujos requieren repetición de B16 después de su integración segura. Las conclusiones se limitan a Windows/Docker/MySQL IT de esta ejecución; no representan producción, otra máquina o carga externa sostenida.

## Compatibilidad B02 revisada durante la integración B04

9 de diciembre de 2026. Luis autorizó expresamente una revisión puntual y la corrección exclusiva de la expectativa desactualizada en `B16RendimientoMysqlTest.java`. La prueba y su diseño original pertenecen a Andrés (`andrxs-ca10`), commit `7690df2`; no se altera esa autoría ni se declara su conformidad con esta corrección.

En ese commit, `DisponibilidadController` respondía a `/disponibilidad/resultados` con `disponibilidad/formulario`, cuyo título era «Consultar disponibilidad». B02 (`098a2a7`) incorporó la vista `disponibilidad/resultados` y el título «Elegir mesa · La Mesa». La ruta, la consulta real de disponibilidad y el propósito de medir su rendimiento permanecen vigentes. El fallo anterior era la expectativa del contenido de otra pantalla, no una medición de latencia fallida.

Se sustituye únicamente `contains("Consultar disponibilidad")` por `contains("<title>Elegir mesa · La Mesa</title>")`, manteniendo la verificación de identidad de la página esperada. Permanecen sin cambios HTTP 200, autenticación/CSRF, cinco calentamientos, 30 muestras secuenciales, diez concurrentes, límite estricto menor de 3000 ms, barrera y tiempos máximos, pool Hikari máximo cinco, timeout de adquisición de 5000 ms, pico observado de conexiones, percentiles y medición de sincronización/persistencia. No se elimina, omite ni deshabilita ninguna prueba ni se modifica la aplicación B02 para satisfacerla.

La evidencia original de esta página conserva su fecha y entorno; los resultados de la nueva ejecución integrada se registran separadamente en `concurrencia-reservas.md`. B04 continúa parcial hasta verificar también B07/B11; esta corrección no cierra B16 globalmente ni B17.

La nueva ejecución oficial integrada terminó con **266 aprobadas, 0 fallidas, 0 errores, 0 omitidas y BUILD SUCCESS**, incluidos los dos casos B16 y el empaquetado Spring Boot. En Java 25.0.4.1/MySQL 8.4 aislado: 30 secuenciales p95 262 ms y máximo 310 ms; diez concurrentes p95/máximo 425 ms; Hikari pico activo 3 de 5 y pico en espera 9; sincronización 7 ms sobre 108 mesas con estados conservados. Se mantuvo el límite estricto de 3000 ms. Estas cifras corresponden a esta ejecución local del conjunto integrado, no sustituyen la evidencia histórica ni prueban un SLA.

# B17 — Regresión del backend de Andrés

Actualización integrada posterior, conservando esta evidencia y autoría: [cierre B04/B17](cierre-b04-b17.md), desde dev `818fb6ef`. Las dependencias enumeradas al final de este registro son históricas; consultar la matriz vigente y sus pendientes B14/aceptación final.

Fecha de registro: 9 de diciembre de 2026. Rama: `hu-08_regresion-backend`.

## Alcance de esta evidencia

Se ejecutó `scripts/probar.ps1` en cada rama de Andrés con Temurin Java 25.0.5, Maven Wrapper 3.9.11 y MySQL 8.4 de integración aislado en `127.0.0.1:3326`. El script ejecutó `clean verify`; no se usó H2 ni se modificó la base operativa. Las cifras son resultados independientes por rama, no una suma de pruebas únicas ni una prueba del conjunto integrado.

| Funcionalidad | Rama y commit local verificado | Resultado de `clean verify` | Límite principal registrado |
|---|---|---:|---|
| B06 — Gestión de mesas | `hu-02_registro-edicion-mesas` — `44ed719` | 150 aprobadas; 0 fallidas, errores u omitidas. 32 pertenecen a las cuatro clases B06, incluidas 3 pruebas MySQL de concurrencia. | La autorización global de `/recepcion/**` necesita coordinación en `IamConfig`; `EstadoMesa` sigue pendiente del contrato compartido. T8 no se declara completo. La referencia visual de pantalla 13 no se contrastó con Figma. |
| B08 — Búsqueda de clientes | `hu-12_buscar-cliente` — `68a540f` | 134 aprobadas; 0 fallidas, errores u omitidas. | Falta coordinar el matcher exacto de recepción en `IamConfig` y enlazar la vista desde el portal compartido. La UI registrada es provisional frente a Figma. |
| B03 — Creación de reservas | `hu-04_creacion-reservas` — `5d5bef0` | 128 aprobadas; 0 fallidas, errores u omitidas. | La concurrencia HTTP y la traducción coordinada de conflictos dependen de B04. Notificación B12 y comprobante B13 no están integrados; HU-04 permanece parcial. |
| B07 — Panel y acciones de recepción | `hu-05_panel-reservas-dia` — `5d39837` | 143 aprobadas; 0 fallidas, errores u omitidas. Incluye B03 en su historia; 15 casos corresponden a `RecepcionMysqlTest`. | Depende de B03 y B04. La entrada desde `PortalController` compartido y la referencia visual oficial requieren coordinación. |
| B09 — Roles y permisos administrativos | `hu-08_gestion-roles-permisos` — `548882e` | 124 aprobadas; 0 fallidas, errores u omitidas. | No se modificó IAM compartido. Falta la revisión visual con Figma y revisión de otro integrante; no se declara terminado el flujo administrativo integrado. |
| B16 — Rendimiento y operación | `hu-03_medicion-rendimiento` — `7690df2` | 120 aprobadas; 0 fallidas, errores u omitidas. | RNF-01 solo mide disponibilidad; RNF-02 aporta medición de sincronización; RNF-06 no queda demostrado por un único diagnóstico local. |
| Línea base B17 en `dev` | `hu-08_regresion-backend` parte de `4819f6b` | 118 aprobadas; 0 fallidas, errores u omitidas. | Es la regresión de la línea base, no del conjunto B03/B06/B07/B08/B09/B16 integrado. |

Los informes propios de cada rama conservan el desglose de casos y el entorno empleado: `b06-gestion-mesas.md`, `b08-busqueda-clientes.md`, `b03-creacion-reservas.md`, `b07-panel-recepcion.md`, `b09-roles-permisos.md` y `b16-medicion-rendimiento.md`.

## Relación entre B03 y B07

`hu-05_panel-reservas-dia` tiene como ancestro directo el commit `5d5bef0` de `hu-04_creacion-reservas`. Por tanto, B07 depende de B03 en el historial y en sus tipos/servicios de reserva. Para preservar la revisión separada y el flujo de la guía, B03 debe enviarse primero a `dev`; el PR de B07 debe abrirse contra `dev` después de integrar B03 y resolver la dependencia B04. No abrir el PR B07 contra `dev` antes de integrar B03, porque entonces incluiría ambos módulos. No se debe rebasar ni reescribir el historial.

## Navegador y aceptación funcional

Las notas de B06, B08, B03, B07 y B09 registran sus verificaciones de Chrome/Playwright y los anchos ensayados. En esta pasada de cierre B17 no se repitieron los recorridos del navegador. B06 registra tres anchos de lista/edición, rechazo de duplicados y estado inválido y guardado con PRG; B08 registra búsqueda con resultados y vacía, detalle mínimo y seis anchos; B07 registra seis medidas y la corrección del desbordamiento detectado a 320 px; B09 registra cuatro rutas administrativas en seis anchos y tres flujos. Estas comprobaciones no sustituyen T1–T11 integrados ni certifican WCAG completo. B16 es una medición de backend.

## Resultados de rendimiento registrados por B16

En la corrida completa final de B16 se reportaron: disponibilidad secuencial p95 56 ms y máximo 58 ms; diez solicitudes concurrentes p95/máximo 344 ms; sincronización 8 ms para 36 mesas; `/estado/listo` devolvió HTTP 200; pool Hikari máximo 5, con pico observado de 3 conexiones activas y 9 en espera. Son mediciones de ese equipo y esa carga local; no constituyen una garantía de producción ni un SLA.

## Revisión de cambios y privacidad

Se revisaron los archivos cambiados frente a `dev` y los parches de las seis ramas de funcionalidad. No se encontraron `.env`, buzones locales, archivos privados, claves privadas, tokens con formatos conocidos ni términos de planificación privada en los cambios revisados. El único resultado positivo de una heurística amplia de credenciales fue una cadena de formulario en la prueba B16; el valor enviado se obtiene de una variable de entorno y no hay una contraseña literal en ese código. La revisión fue estática y por patrones; no reemplaza un escáner dedicado ni garantiza la detección de cualquier secreto.

Las pruebas produjeron logs locales bajo `FASE 6/La-Mesa/.tools/`, directorio ignorado por Git; esos logs no forman parte de los commits. No se añadieron `.env` ni datos privados al índice.

## Pendientes antes del cierre académico

- Coordinar con Luis el permiso global exacto y el contrato compartido de estado de mesa; revisar concurrencia B03/B04 y las reglas de conflictos.
- Integrar y probar conjuntamente B03 con B07, y resolver los enlaces del portal compartido sin duplicar mappings.
- Completar dependencias de B03 con B12/B13 y revisar el acceso de B08/B09 con las reglas IAM efectivas.
- Obtener la referencia Figma y completar la validación visual/accesible de las pantallas afectadas.
- Ejecutar T1–T11 sobre la aplicación integrada, revisar el conjunto de ramas con otro integrante y repetir `clean verify` después de cada integración.
- La regresión de este documento es evidencia local por rama; no es aprobación de PR, integración a `dev` ni cierre de B17.

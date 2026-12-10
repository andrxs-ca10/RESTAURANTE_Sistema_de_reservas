# Auditoría de cumplimiento — fuentes Fase 1 a Fase 5

## Estado vigente tras PR #22–24

Ver [validación definitiva](entrega-validacion-definitiva.md): 365 pruebas sin fallos/errores/omisiones, 37 HTTP, Docker y cuatro contextos verificados; correcciones visuales conservadas, B14 externo documentado y B17 de Laura incorporados. La revisión humana y los límites de accesibilidad/compatibilidad permanecen explícitos. Las notas inferiores describen revisiones anteriores y no sustituyen este estado.


Revisión local del 10 de diciembre de 2026, rama `hu-06_estabilizacion-integracion-final`. El plazo informado por Luis es 10 de diciembre, 08:00 America/Bogota. Esta matriz identifica cobertura y brechas; no certifica entrega definitiva, aprobación de compañeros ni cierre B17.

## Estado vigente tras PR #21

Ver [cierre B04/B17](cierre-b04-b17.md), desde dev `818fb6ef`: matriz actualizada de doce HU/veinte RF y T1–T11, HTTP B07/B11, Docker/persistencia, cuatro contextos y 17 pantallas más 05B/08B en seis anchos. Las secciones inferiores son históricas: sus módulos ausentes y carreras pendientes se sustituyen por el estado vigente. B14 y aceptación humana/visual siguen abiertas.

## Actualización histórica previa a publicación

El fetch posterior incorporó `origin/dev` en `cd89ddfb5add98b7de2adf1e6cc42b4c8885f58e`, con los PR #18 (B13), #19 (B12) y #20 (B11). Se integran sus commits originales por merge, sin duplicar funcionalidades ni atribuir su autoría al integrador. La matriz siguiente se conserva como **auditoría histórica anterior a ese fetch**: sus referencias a módulos ausentes ya no describen el árbol preparado para publicar.

Estado actualizado: las 17 pantallas principales tienen rutas; la 10 ahora está en `/cliente/reservas/{id}/editar`. Están incorporadas modificación/cancelación propias, bandeja de notificaciones y comprobante/QR protegido. Creación redirige ahora al comprobante del propietario, sustituyendo el detalle temporal. Esto acredita incorporación funcional, no aceptación visual de las 17 pantallas ni finalización de todas las HU.

La regresión posterior al merge se registra en [estabilización](estabilizacion-integracion-final.md). B04 continúa parcial: las carreras propias B11 de servicio no sustituyen la matriz HTTP cruzada completa de creación/modificación/cancelación/recepción. B14 y entrega SMTP externa, revisión humana y aceptación visual/accesible permanecen pendientes. El navegador descrito anteriormente se ejecutó sobre el árbol previo; no se atribuye ese recorrido a los nuevos módulos.

## Auditoría histórica anterior a los PR #18–20

## Fuentes y método

Se extrajeron los DOCX y PDF conservados en `reference/FASE 1` a `reference/FASE 4` y el PDF corregido de Fase 5 (58 páginas). Se contrastaron criterios de aceptación, 20 RF, 8 RNF, 14 RN, arquitectura, secuencia y estados, esquema SQL, fichas 01–17 y guion T1–T11. Se renderizaron las 17 fichas Desktop de Fase 5, páginas pares 6–38, para revisión panorámica; ese contraste no sustituye una comparación exhaustiva con tokens Figma ni la prueba de todas las variantes Mobile/Tablet.

La implementación se inspeccionó por rutas, servicio autorizado, transacción JDBC, consultas y triggers, plantillas y pruebas. La evidencia ejecutada de esta sesión se centraliza en [estabilización](estabilizacion-integracion-final.md). Los resultados antiguos se conservan como histórico y no se suman para declarar pruebas únicas.

## Fases y decisiones de consistencia

| Fuente | Contraste con el código y brecha |
|---|---|
| Fase 1, §5, doce HU | Se conserva el MVP HU-01–12. Falta HU-07 de B11; la creación no satisface RF-06 sin B12. No se crean HU ficticias para recuperación. |
| Fase 2, §1–5 | RF-01–05, 07–10, 13–20 tienen componentes, con límites de RF-20/correo externo. RF-06 depende de B12 y RF-11/12 de B11. RNF-01/05/06/08 requieren evidencia más amplia que una regresión local. |
| Fase 3, casos/actividades/secuencia | Se conservan autenticación previa, revalidación de disponibilidad en la escritura y separación por capas. Creación, confirmación y reubicación usan transacciones y el SQL real. La secuencia completa todavía no genera notificación B12; modificación/cancelación B11 faltan. |
| Fase 3, estados/componentes | PENDIENTE/CONFIRMADA/CANCELADA/FINALIZADA y transiciones provienen del SQL. No se inventa reactivación, finalización automática, penalización, reportes ni pantalla de configuración. Reportes/configuración están sujetos a RT-05 en el propio documento. |
| Fase 4 corregida y SQL | Se respeta un rol por usuario y N:M rol–permiso, que corrige la multiplicidad conceptual de Fase 3. El documento cuenta nueve tablas; el SQL agrega `secuencias_reserva` y define diez originales. Se preservan esos diez objetos de datos y las tres tablas auxiliares IAM V001. No hay migraciones nuevas. |
| Fase 5, capítulos 7–11 | Se contrasta inventario de pantallas/variantes y T1–T11. La existencia de plantilla no aprueba la HU ni acredita fidelidad visual. Las extensiones 05B/08B y pantalla 10 siguen con sus propietarios. |

El contrato de persistencia vigente es el SQL corregido. Se reutilizan cinco procedimientos, dieciséis triggers, vistas, claves y CHECK; el usuario web conserva privilegios mínimos. Los cambios de contacto actualizan el usuario referenciado, sin reescribir reservas: no existe en el modelo una instantánea histórica independiente de nombre/teléfono y no se agrega una tabla para simularla.

## Doce historias de usuario

| HU | Cobertura existente | Estado y pendiente de aceptación |
|---|---|---|
| 01 Registro | Registro con validación, BCrypt, unicidad y rol CLIENTE; IamMysqlTest | Implementada y cubierta por regresión; revisión humana/entrega general pendiente. |
| 02 Mesas | B06: alta/edición, número único, capacidad, estados manuales y restricciones SQL | Funcional; se corrige el matcher y su navegación sin cambiar el motor B06. Comparación visual completa pendiente. |
| 03 Disponibilidad | B01/B02: consulta SQL por intervalo, capacidad, selección lista/plano y GET B03 | Se conecta el tramo antes pendiente B02→B03. La selección no bloquea ni garantiza una escritura posterior. |
| 04 Crear reserva | B03: identidad, validación, transacción, código/estado SQL y detalle propio | **Parcial**: RF-06 B12, comprobante/QR B13 y entrega externa B14 pendientes. El detalle temporal no sustituye un comprobante QR. |
| 05 Panel diario | B07 integrado localmente: fecha, tres estados, orden, conteos, detalle, confirmar/reubicar | Integración funcional y pruebas de concurrencia añadidas; revisión de otro integrante y visual pendiente. |
| 06 Duplicados/concurrencia | B04: reglas SQL, 409/503, rollback, creación y acciones reales B07 | **Parcial**: faltan carreras contra modificación/cancelación reales B11. No declarar cierre completo. |
| 07 Modificar/cancelar | El SQL conserva reglas, liberación y transiciones; no hay módulo web B11 integrado | **Pendiente de Daniela**. No se añaden sustitutos, controladores provisionales ni acciones falsas. |
| 08 Roles/auditoría | B09 e IAM: permisos dinámicos, cambios confirmados, auditoría y revocación | Funcional en backend; se corrige navegación con permisos limitados. Sin aprobación humana ni certificación visual completa. |
| 09 Sesión | Login/logout, bloqueo, CSRF, vigencia, destino según rol y permisos efectivos | Cubierta por regresión; no se reduce ninguna guardia para habilitar navegación. |
| 10 Perfil | Datos propios, unicidad, identidad y BCrypt conservado | Cubierta por regresión; no introduce modificación de reservas. |
| 11 Historial | B10: próxima reserva, lista ordenada, estados y detalle propio | Lectura funcional. Se ocultan enlaces sin permiso; modificar/cancelar continúan pendientes B11. |
| 12 Buscar cliente | B08: nombre, teléfono o correo, consultas parametrizadas, proyección autorizada | Funcional; matcher propio BUSCAR_CLIENTES y acceso desde recepción. Sin exposición de hashes o sesiones. |

## Diecisiete pantallas principales y variantes imprescindibles

| # | Referencia Fase 5 | Ruta/componente real | Brecha |
|---|---|---|---|
| 01 | p.6–7 Inicio | `/` | Ilustración informativa; no se presenta como disponibilidad real. |
| 02 | p.8–9 Login | `/login` | Destinos ahora respetan permisos efectivos. |
| 03 | p.10–11 Registro | `/registro`, confirmación `/login?registro` | Checklist/validación existentes; fidelidad completa pendiente. |
| 04 | p.12–13 Recuperar | `/recuperar`, código y nueva clave | Buzón local verificado por tests; SMTP real B14 pendiente. No confundir modo local con entrega externa. |
| 05 | p.14–15 Dashboard | `/cliente` | Bandeja de notificaciones 05B no integrada (B12). |
| 06 | p.16–17 Consulta | `/disponibilidad` | Parámetros y mensajes reales; no hay franjas o aforo inventados. |
| 07 | p.18–19 Lista/plano | `/disponibilidad/resultados` | Se habilita continuación B03 con radio requerido y criterios; incluye 07B sin bloquear mesa. |
| 08 | p.20–21 Crear/confirmar | GET `/cliente/reservas/nueva`, POST `/cliente/reservas` | Resumen/código propio mediante detalle temporal; 08B/QR B13 y notificación B12 pendientes. |
| 09 | p.22–23 Historial | `/cliente/reservas`, `/{id}/detalle` | Modificación/cancelación y modal asociados dependen de B11. |
| 10 | p.24–25 Modificar | Sin endpoint B11 integrado | **Ausente**; trabajo de Daniela. No se enlaza a una ruta inexistente. |
| 11 | p.26–27 Perfil | `/mi-perfil` | Existente con validación y propiedad. |
| 12 | p.28–29 Recepción | `/recepcion`, `/recepcion/reservas`, detalle y POST reales | Entrada conectada, permiso de lectura independiente y acciones 409/503; no se afirma equivalencia visual completa. |
| 13 | p.30–31 Mesas | `/recepcion/mesas`, alta/edición B06 | Formulario real; el estado inicial LIBRE sigue el contrato SQL, sin asignación libre de estados de reserva. |
| 14 | p.32–33 Buscar | `/recepcion/clientes`, detalle B08 | Tres criterios y vacío; solo personal autorizado. |
| 15 | p.34–35 Usuarios | `/admin/usuarios` y confirmación B09 | Verificar presentación contra Figma; no reimplementar IAM. |
| 16 | p.36–37 Permisos | `/admin/permisos` y confirmación B09 | Conserva auditoría y revocación; no requiere una pantalla de configuración del restaurante. |
| 17 | p.38–39 Auditoría | `/admin/auditoria`, lista y detalle B09 | Proyección autorizada y datos reales; filtro/detalle según módulo existente. |

Hay dieciséis pantallas principales con rutas de sus funciones existentes y una principal ausente (10). Esto **no equivale a dieciséis pantallas completamente aceptadas**: 05/08/09 tienen dependencias y varias vistas todavía requieren conformidad visual. Las variantes de notificación y QR están ausentes aunque no agreguen HU principales nuevas.

## Flujos T1–T11 y requisitos no funcionales

T1/T2/T11 tienen cobertura IAM; T3 se verifica hasta el detalle propio, sin aprobar notificación/QR; T4 tiene conflictos reales; T5/T6 completos quedan pendientes B11; T7 integra recepción; T8/T9/T10 disponen de backend y vistas existentes. El recorrido de navegador de esta sesión se registra por separado con sus acciones realmente ejecutadas. No se heredan como nuevos los 45 checks históricos ni se afirma recorrer Figma Present.

RNF-01 se mide en disponibilidad/sincronización con B16; no prueba todos los flujos ni producción. RNF-02/04 se contrastan con estados persistidos, rollback y concurrencia reales. RNF-03 conserva autenticación, permisos, CSRF y propietario. RNF-05/08 necesitan evaluación visual/accesible completa y usuarios/navegadores adicionales; RNF-06 no se demuestra por un healthcheck local. RNF-07 conserva monolito modular, capas MVC/JDBC y pruebas focalizadas.

## Pendientes imprescindibles de entrega

1. Integrar las versiones revisadas de B11/B12/B13/B14 sin sobrescribir su trabajo; repetir regresión y carreras B04 contra modificación/cancelación.
2. Completar notificación transaccional, cero envío por rollback, bandeja, QR protegido/decodificable y evidencia SMTP externa según contratos de sus propietarios.
3. Ejecutar T3/T5/T6 completos con esos módulos; revisión cruzada del conjunto y validación de pantallas/variantes faltantes.
4. Reconciliar el cambio mínimo B02→B03 con la rama futura de Daniela. No interpretar esta autorización de Luis como conformidad de Daniela.
5. Revisar la evidencia de esta rama antes de autorizar cualquier publicación. Main y el entorno operativo permanecen protegidos.

# Consulta de disponibilidad — B01 / HU-03

## Alcance disponible

La pantalla 06 permite consultar fecha, hora inicial/final y personas con datos reales. `GET /disponibilidad` muestra el formulario; `GET /disponibilidad/resultados` ejecuta la consulta y devuelve el formulario con resumen real o resultado vacío. Ninguna ruta crea reservas, bloquea mesas ni recalcula masivamente sus estados.

La referencia visual es el PDF corregido de Fase 5, páginas 16–17. Se reutilizan logo, fragmento de navegación y tokens existentes. CSS y JavaScript propios evitan editar los recursos compartidos con otros módulos.

La vista detallada 07/07B y la selección gráfica corresponden a Daniela B02 y siguen pendientes de integración. No se crea una plantilla `resultados.html` provisional ni un enlace a creación inexistente. El controlador entrega los datos reales necesarios; al integrar B02 se coordinará únicamente la resolución de la vista, conservando rutas y modelo. El resumen de B01 no se presenta como una pantalla 07/07B terminada ni completa HU-03.

## Contratos para los otros módulos

Se conservan los nombres y firmas de los [contratos documentales publicados](https://github.com/andrxs-ca10/RESTAURANTE_Sistema_de_reservas/blob/7c9a7be162b70ea54ae499559e1960cebc498d33/FASE%206/La-Mesa/docs/colaboracion/Contratos-Tecnicos-La-Mesa.md), consultados como referencia sin reincorporarlos a esta rama.

- `DisponibilidadService.consultar(ConsultaDisponibilidadForm): List<MesaDisponible>`.
- `DisponibilidadRepository.consultar(IntervaloReserva): List<MesaDisponible>`.
- `ConsultaDisponibilidadForm`: `LocalDate fecha`, `LocalTime horaInicio`, `LocalTime horaFin`, `int personas`, con accesores JavaBean y `aIntervalo()`.
- `IntervaloReserva`: record con esos cuatro campos, intervalo del mismo día `[inicio, fin)`.
- `MesaDisponible`: record con `long idMesa`, `int numero`, `int capacidad`, `String ubicacion`.

Modelo Thymeleaf de una consulta válida:

| Atributo | Tipo / significado |
|---|---|
| consulta | Formulario con los criterios ingresados. |
| criterios | IntervaloReserva validado. |
| mesas | Lista inmutable de MesaDisponible, posiblemente vacía; orden del procedimiento: capacidad, número. |
| consultaRealizada | true únicamente después de una consulta completada. |
| sinResultados | true cuando la consulta válida no encontró mesas. |
| puedeReservar | Ayuda de presentación: cliente con GESTIONAR_RESERVAS_PROPIAS. No autoriza una escritura por sí misma. |
| fechaHoy | Fecha de Bogotá para el formulario. |

Daniela consume este modelo para B02. Andrés consume las proyecciones e intervalo acordados para B03 y debe volver a validar al guardar; una selección o consulta previa no garantiza disponibilidad definitiva. No se implementa ReservaService ni componentes de esos integrantes.

## Validación, seguridad y errores

- El binding acepta únicamente fecha, horaInicio, horaFin y personas. Las horas son locales sin offset y con segundos completos; no se inventan franjas de tiempo.
- Bean Validation y el servicio comprueban presencia, personas positivas, intervalo ordenado, precisión y compatibilidad técnica con DATE/INT SQL. La fecha pasada se rechaza usando el Clock existente en America/Bogota. El rango técnico de tipos no es un horizonte máximo de reservas.
- Horario de servicio, anticipación mínima, capacidad y solapamientos se delegan a `sp_mesas_disponibles`; sus valores proceden del esquema y configuración existentes. No se copia el motor de reglas a Java.
- El repositorio enlaza cuatro parámetros JDBC tipados; no concatena entradas en SQL. El servicio usa una transacción de lectura con límite corto y conserva el orden/proyección del procedimiento.
- El matcher específico y el servicio exigen CLIENTE, RECEPCIONISTA o ADMINISTRADOR junto con CONSULTAR_DISPONIBILIDAD. La autorización del servicio también protege llamadas sin controlador. Los demás matchers y el IAM permanecen sin cambios.
- Los errores de datos vuelven al formulario con mensajes contextuales. El SIGNAL de validación del procedimiento se traduce a un mensaje controlado. Una indisponibilidad JDBC/transaccional devuelve HTTP 503, sin causas SQL ni datos de conexión y sin presentarla como lista vacía o éxito.
- Las horas y el estado operativo actual no reemplazan la consulta por fecha/intervalo. OCUPADA/RESERVADA no se excluyen indiscriminadamente de un intervalo futuro; INACTIVA/MANTENIMIENTO sí se excluyen según el SQL.

## Pruebas y evidencia

7 de diciembre de 2026: Maven Wrapper `verify` aprobó **101 pruebas**, cero fallos, errores u omisiones, y generó el JAR: 45 existentes más 56 nuevas (19 de servicio, una de repositorio y 36 MySQL/HTTP).

Los casos cubren validación, parámetros JDBC, capacidad, horarios y anticipación configurables, estados, solapamientos, intervalos contiguos, vacíos, roles/permisos, autorización de servicio, lectura transaccional, errores seguros y ausencia de escrituras durante la consulta. Las pruebas MySQL exigen entorno de integración y 127.0.0.1:3326; los fixtures se revierten. Clock y el reloj SQL de la conexión de pruebas se controlan sin cambiar el reloj del servidor.

Chrome ejecutó **33 comprobaciones adicionales**: acceso/login, contador, consulta real, vacío, error contextual, etiquetas, referencias accesibles y controles táctiles. Se revisaron 320, 390, 480, 768, 1024 y 1440 px sin desbordamiento y sin errores JavaScript. Son comprobaciones focalizadas, no una certificación WCAG completa ni una ejecución del flujo de reserva B03.

Pruebas independientes de BD:

```powershell
.\mvnw.cmd -B '-Dtest=DisponibilidadServiceTest,DisponibilidadRepositoryTest,ArranqueSinBaseDatosTest' test
```

La suite completa utiliza el [entorno de integración existente](pruebas.md), con configuración privada propia y jamás contra la base operativa. Usar una compilación limpia al cambiar entre ramas para no reutilizar clases de módulos ausentes. No compartir credenciales ni crear otras sobre volúmenes existentes.

## Integración pendiente

B01 no depende del código de sincronización B05 para consultar intervalos. Las ramas permanecen separadas. Pendientes: revisión/publicación autorizada de estos cambios, integración de B02 con el modelo y de B03 con revalidación transaccional. Los DTO están implementados localmente; su presencia no acredita aún disponibilidad en dev ni aprobación de otros integrantes.

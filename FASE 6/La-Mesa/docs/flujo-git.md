# Git y GitHub — La Mesa

La línea base ya publicada mediante PR#3/#4 conserva las fases anteriores y el historial; no repetir su importación ni fabricar aportes retrospectivos.

## Referencia operativa única

Los comandos de clonado, identidad, ramas, staging limitado a la tarea, commits, actualización, conflictos, dependencias B03/B04, revisión y publicación están en la [guía colaborativa](colaboracion/Guia-Trabajo-Colaborativo-La-Mesa.md). Las [responsabilidades, criterios y ramas asignadas](colaboracion/Matriz-Propiedad-Archivos-La-Mesa.md) y los [contratos técnicos](colaboracion/Contratos-Tecnicos-La-Mesa.md) completan esa referencia.

Flujo: hu-x_descripcion → dev → main. Las HU se integran progresivamente en dev mediante PR aprobado por otro integrante, con revisiones distribuidas y Merge commits. main conserva la línea base hasta un único PR final de todas las funcionalidades terminadas, integradas, probadas y documentadas; solo una entrega parcial solicitada por el instructor permite adelantar una publicación. Cada autor conserva sus correcciones y coordina los conflictos relacionados con su módulo.

## Historias oficiales y propuesta de nombres

Fuentes primarias conservadas: [Fase 1](../../../FASE%201/Sistema_reserva_restaurante_Fase1.docx), sección de historias y tabla resumen; [Fase 2](../../../FASE%202/Sistema_reservas_restaurante_Fase_2%20.docx), sección 5, matriz de trazabilidad. Se revisaron ambos documentos del clon oficial. Los nombres de la tabla siguen el resumen de la fase 2; los sufijos de rama son su abreviación técnica sin tildes. Se conserva el cero inicial del identificador oficial.

| HU oficial | Descripción oficial | Rama propuesta |
| --- | --- | --- |
| HU-01 | Registro de clientes | `hu-01_registro-clientes` |
| HU-02 | Registro y edición de mesas | `hu-02_registro-edicion-mesas` |
| HU-03 | Consulta de disponibilidad | `hu-03_consulta-disponibilidad` |
| HU-04 | Creación de reservas | `hu-04_creacion-reservas` |
| HU-05 | Panel de reservas del día | `hu-05_panel-reservas-dia` |
| HU-06 | Prevención de duplicados y overbooking | `hu-06_prevencion-duplicados-overbooking` |
| HU-07 | Cancelación / modificación de reservas | `hu-07_cancelacion-modificacion-reservas` |
| HU-08 | Gestión de roles y permisos | `hu-08_gestion-roles-permisos` |
| HU-09 | Iniciar/Cerrar sesión | `hu-09_iniciar-cerrar-sesion` |
| HU-10 | Editar perfil cliente | `hu-10_editar-perfil-cliente` |
| HU-11 | Historial de reservas | `hu-11_historial-reservas` |
| HU-12 | Buscar cliente | `hu-12_buscar-cliente` |

Estas doce ramas son una propuesta y no se crearon. La existencia de una HU en el documento no indica que esté terminada. IAM, registro y perfil ya forman parte del avance; cualquier rama posterior de esas HU debe contener trabajo nuevo y verificable. La recuperación RF-20 no tiene HU independiente en la matriz oficial: no se inventa HU-13. Los puntos/prioridades y algunas dependencias cambian entre las fases 1 y 2; no se alteraron los originales ni se trasladaron esas diferencias a nuevas numeraciones.

## Privacidad y alcance

No publicar estimaciones internas, comparaciones de esfuerzo, rutas personales ni secretos en archivos, commits, PR o issues. La documentación no declara implementadas las funciones propuestas ni aprobación ajena. Véanse las [instrucciones comunes](../../../AGENTS.md).

# Git y GitHub para el avance La Mesa

## Línea base y ramas

Repositorio oficial: https://github.com/andrxs-ca10/RESTAURANTE_Sistema_de_reservas

La importación conserva el historial y las fases anteriores. La base inspeccionada de `main` es `09aa11c282933bd9fd146f31b523a9f75819e779`. Al preparar esta copia no existía `dev` remota; se creó localmente desde `origin/main` y después se creó `chore/linea-base-fase6` desde `dev`. No se realizaron commits, push ni merges durante la preparación. Los cambios de importación quedan en el índice para revisión; no pertenecen aún a un commit de la rama.

La rama técnica se integra por PR `chore/linea-base-fase6 → dev`. Después de revisar y validar `dev`, se abre otro PR `dev → main`. Las historias siguientes parten de `dev` con la línea base ya integrada y siguen `hu-x_descripcion → dev → main`. No crear ramas de historias para aparentar aportes anteriores ni dividir artificialmente esta importación.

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

## Publicar la línea base preparada: ejecutar después de revisar

Estos comandos son para el propietario que publicará el avance; no se ejecutaron durante la preparación. Ejecutarlos en el clon independiente, nunca en la carpeta original que hereda el Git del perfil de Windows.

```powershell
Set-Location 'C:\Users\Public\Documents\La-Mesa-GitHub\RESTAURANTE_Sistema_de_reservas'
git branch --show-current
git status --short
git diff --cached --check
git diff --cached --stat
git config --get user.name
git config --get user.email
```

La rama debe ser `chore/linea-base-fase6`. Cada persona configura su identidad real si falta o es incorrecta; no usar identidades de otros integrantes. Revisar el diff preparado y la revisión de seguridad. Antes de publicar, actualizar las referencias sin cambiar archivos:

```powershell
git fetch origin
git log -1 --oneline origin/main
git ls-remote --heads origin dev chore/linea-base-fase6
```

Si `main` cambió desde la base indicada o alguien ya publicó alguna de esas ramas, coordinar y revisar la divergencia antes de continuar. No sobrescribir con force push. Si las referencias siguen siendo las inspeccionadas:

```powershell
git commit -m "chore: incorporar linea base del avance fase 6"
git push --set-upstream origin dev
git push --set-upstream origin chore/linea-base-fase6
```

El primer push publica `dev` en el commit base de `main`. El segundo publica el commit real de importación. No se publica directamente a `main`.

## Pull Requests de incorporación y entrega

1. En GitHub abrir Pull requests → New pull request. Seleccionar **base: dev** y **compare: chore/linea-base-fase6**.
2. Título sugerido: `chore: incorporar linea base del avance fase 6`. Describir que es código existente, sus límites y las verificaciones reales de `revision-linea-base.md`. Confirmar que Files changed solo añade la línea base y sus protecciones Git y no modifica las fases 1 a 5.
3. Solicitar revisión a un integrante autorizado. Comprobar que no hay secretos y validar instalación/pruebas. El autor del commit debe corresponder a quien realmente incorpora el avance; no crear aportes ficticios.
4. Integrar el PR únicamente tras la revisión del equipo. Esa acción no se realizó durante esta preparación.
5. Con `dev` revisada y validada, abrir un segundo PR con **base: main** y **compare: dev**. Revisar el conjunto del avance y aprobarlo antes de integrarlo. No mezclar cambios directamente en `main`.

Si el repositorio dispone de protecciones, respetar sus revisiones y comprobaciones. Es recomendable proteger `main` y `dev` contra pushes directos; esta preparación no cambió ajustes remotos.

## Trabajo real de cada integrante después de integrar la línea base en dev

Clonar en una carpeta nueva fuera de cualquier otro repositorio. Ejemplo para HU-02, siempre que esa tarea haya sido acordada y aún requiera trabajo:

```powershell
git clone https://github.com/andrxs-ca10/RESTAURANTE_Sistema_de_reservas.git
Set-Location RESTAURANTE_Sistema_de_reservas
git switch --track origin/dev
git pull --ff-only origin dev
git switch -c hu-02_registro-edicion-mesas
```

Abrir `FASE 6/La-Mesa` en VS Code y seguir su README para generar las credenciales propias y ejecutar. El `.env` es local de cada integrante. En un equipo que ya tiene la instalación La Mesa, conservar la carpeta original y sus credenciales; no generar otras claves sobre su volumen existente.

Después de realizar cambios propios y ejecutar las pruebas apropiadas, volver a la raíz Git:

```powershell
git status --short
git add -- "FASE 6/La-Mesa"
git diff --cached --check
git diff --cached --stat
git diff --cached
# Confirmar identidad real y que el índice no contiene secretos antes del commit.
git commit -m "feat(hu-02): registrar y editar mesas"
git push --set-upstream origin hu-02_registro-edicion-mesas
```

El mensaje es un ejemplo para un cambio realmente implementado de HU-02; no ejecutarlo para funciones que no se hicieron. Abrir PR **hu-02_registro-edicion-mesas → dev**, describir el problema, lo que cambió y las pruebas, y pedir revisión. Cada integrante usa la HU acordada, su identidad y sus aportes reales. Una rama existente se consulta y coordina antes de crear otra; no trabajar simultáneamente sobre la misma rama sin acuerdo. Los cambios aprobados de `dev` llegan a `main` mediante un PR posterior de entrega.

Nunca agregar `.env` con `git add -f`, ZIP, correos, códigos, volcados privados, `target` ni logs. Los SQL académicos originales y la migración pública sí forman parte de las fuentes.

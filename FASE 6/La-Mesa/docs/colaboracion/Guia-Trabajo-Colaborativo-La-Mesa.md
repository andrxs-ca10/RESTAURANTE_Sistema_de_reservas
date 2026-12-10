# Guía común de trabajo colaborativo — La Mesa

Fecha: 7 de diciembre de 2026. Guía común del repositorio; los comandos son procedimientos para el trabajo autorizado y no una autorización automática para ejecutarlos. La incorporación documental no implementa funcionalidades ni acredita conformidad expresa de Andrés y Daniela con los contratos. No reemplaza las futuras guías individuales.

Relacionados: [contratos](Contratos-Tecnicos-La-Mesa.md), [propiedad](Matriz-Propiedad-Archivos-La-Mesa.md), [AGENTS](../../../../AGENTS.md).

## 1. Estado y reglas confirmados

Repositorio oficial: https://github.com/andrxs-ca10/RESTAURANTE_Sistema_de_reservas

Cada integrante clona en una carpeta propia, fuera de cualquier otro repositorio Git.

Aplicación relativa a la raíz Git: FASE 6/La-Mesa.

La línea base publicada mediante PR#3/#4 es el antecedente y no debe importarse nuevamente. Comprobar las referencias vigentes con git fetch antes de trabajar. Cada comando posterior se ejecuta en la raíz Git salvo que se indique explícitamente la carpeta de aplicación.

Flujo definitivo: hu-x_descripcion → dev → main. Cada integrante desarrolla en sus ramas HU y las integra progresivamente mediante Pull Requests hacia dev, la rama permanente de integración durante todo el desarrollo. main conserva la línea base estable publicada: no se abren PR hacia main por cada HU ni por cada incremento. Cuando todas las funcionalidades estén terminadas, integradas, probadas y documentadas, se realizará un único PR final de dev hacia main, con revisión de al menos otro integrante. Solo se adelantará una publicación en main si el instructor solicita una entrega parcial. Se utilizarán Merge commits para conservar la trazabilidad de los commits y autores individuales.

Cada PR requiere la revisión y aprobación de al menos otro integrante, sin autoaprobación. Los revisores se asignan por PR entre los otros dos compañeros, alternando la carga entre Luis, Andrés y Daniela según complejidad y experiencia; no se asignan todos los PR a Luis. Andrés y Daniela también se revisan entre sí y revisan los cambios de Luis. Luis participa en revisiones técnicas e integración en B17, priorizando concurrencia, seguridad y contratos compartidos; coordinar no lo convierte en revisor obligatorio ni integrador exclusivo. Cada autor corrige sus propios errores y resuelve coordinadamente los conflictos de sus funcionalidades con los propietarios afectados; la coordinación de archivos no sustituye la revisión del PR.

No rebase ni force push. No publicar ZIP como sustituto de fuentes. La línea base de Luis se reconoce documentalmente sin cambiar author/committer ni fabricar aportes.

## 2. Primer clon y VS Code

Cada integrante usa su computador, su clon, identidad Git, .env, MySQL de desarrollo e integración. En un mismo Docker Desktop, las configuraciones actuales fijan nombres de contenedor/volumen; cambiar solo el project-name de Compose no crea aislamiento. No ejecutar dos copias contra el mismo entorno ni borrar volúmenes para "arreglar" un choque.

Ejemplo en un computador nuevo; comprobar primero que el directorio padre no pertenece a otro repositorio. No usar la carpeta de Luis como sustituto de los entornos de los compañeros:

    Set-Location (Join-Path $env:PUBLIC 'Documents')
    git rev-parse --show-toplevel

Si devuelve una raíz Git, detenerse y escoger una carpeta fuera de ella. Si indica que no es repositorio, se puede clonar en una carpeta nueva:

    $repoEquipo = Join-Path $env:PUBLIC 'Documents\La-Mesa-Equipo'
    if (Test-Path -LiteralPath $repoEquipo) { throw 'El destino ya existe; no sobrescribir' }
    git clone https://github.com/andrxs-ca10/RESTAURANTE_Sistema_de_reservas.git $repoEquipo
    Set-Location $repoEquipo
    git fetch origin
    git switch --track -c dev origin/dev
    git pull --ff-only origin dev
    git status --short --branch

El switch de creación solo aplica al clon nuevo sin rama dev local. En uno existente, usar git switch dev y verificar divergencias; no -C para reemplazar una rama.

Configurar identidad real únicamente en el propio clon:

    $nombreReal = Read-Host 'Tu nombre real'
    $correoGit = Read-Host 'Tu correo GitHub verificado o noreply propio'
    git config user.name $nombreReal
    git config user.email $correoGit
    git config --get user.name
    git config --get user.email

Esto no cambia commits anteriores ni permite usar la identidad de otro integrante. Abrir FASE 6/La-Mesa mediante File → Open Folder de VS Code; recordar que la raíz Git está dos carpetas arriba.

## 3. Preparar entorno sin perder credenciales

Requisitos para ejecutar desde VS Code: JDK25 (JAVA_HOME correcto), Git, Docker Desktop con contenedores Linux y Compose. Maven global no es necesario. Para solo Docker no hace falta JDK/Maven del anfitrión; sí Docker. Internet se requiere para descargas iniciales.

En terminal PowerShell de la aplicación:

    Set-Location 'FASE 6/La-Mesa'
    powershell -NoProfile -ExecutionPolicy Bypass -File scripts/preparar-entorno.ps1

Esta ruta Set-Location parte de la raíz Git. Si la terminal ya está en la aplicación, no repetir el cambio relativo.

El script existente genera claves aleatorias y crea .env **solo si no existe**. Si detecta una instalación la-mesa-mysql o la-mesa-mysql-data sin su .env, se detiene: recuperar de forma privada la configuración original. No regenerar claves sobre un volumen inicializado, no compartir .env y no cambiar contraseñas suponiendo que eso modifica al usuario MySQL persistido.

Si el equipo ya tiene una instalación La Mesa, conservar su carpeta y credenciales. Antes de operar otro clon, coordinar el uso del entorno existente sin copiar secretos al repositorio ni regenerar claves sobre un volumen inicializado.

Si3306 está ocupado por otra aplicación y NO existe instalación La Mesa que se deba conservar:

    powershell -NoProfile -ExecutionPolicy Bypass -File scripts/preparar-entorno.ps1 -Puerto 3307

Los scripts aceptan ese cambio para desarrollo. Para integración, **mantener3326**: probar.ps1, iniciar-app.ps1 -Pruebas y pruebas actuales lo usan explícitamente, aunque compose.pruebas.yaml permita MYSQL_TEST_PORT. No cambiar solo esa variable esperando que todos los scripts/pruebas se adapten.

El ExecutionPolicy Bypass anterior se limita al proceso: no cambia la política persistente de Windows. No usar ejecuciones elevadas globales o cambios de política permanentes como requisito del equipo.

## 4. Ejecución realmente disponible

Desde carpeta de aplicación con su .env propio ya válido:

### Sistema completo por Docker

    docker compose config --quiet
    docker compose up -d --build --wait --wait-timeout 180
    docker compose ps
    curl.exe -i http://localhost:8081/estado/vivo
    curl.exe -i http://localhost:8081/estado/listo

APP_HOST_PORT permite cambiar8081. DB_URL de app en Compose apunta internamente a mysql:3306; no usar localhost para alcanzar otra instancia dentro de ese contenedor. Root no se entrega a Java. El perfil de Compose actual es mysql,dev: no afirmar despliegue productivo ni que las cookies Secure/SMTP productivos se activan sin configurar otra ejecución.

### Spring Boot desde terminal de VS Code

    powershell -NoProfile -ExecutionPolicy Bypass -File scripts/iniciar-bd.ps1
    powershell -NoProfile -ExecutionPolicy Bypass -File scripts/iniciar-app.ps1

Abrir http://localhost:8080. El script importa variables de .env para el proceso; Spring Boot no lee ese archivo automáticamente. Ctrl+C detiene la instancia en primer plano.

### JAR de desarrollo en segundo plano

Después de compilar correctamente:

    powershell -NoProfile -ExecutionPolicy Bypass -File scripts/iniciar-app.ps1 -EnSegundoPlano
    powershell -NoProfile -ExecutionPolicy Bypass -File scripts/detener-app.ps1

iniciar-app.ps1 con -EnSegundoPlano busca JDK25 real, comprueba puerto y registra PID; detener-app.ps1 verifica que corresponda a ese JAR. No detener todos los procesos java del equipo.

### Detener preservando datos

    docker compose stop app mysql

O, si se usa Java fuera de Docker:

    powershell -NoProfile -ExecutionPolicy Bypass -File scripts/detener-bd.ps1

Estos comandos conservan volúmenes. No usar down -v, volume rm, prune ni eliminar bases/datos. Tampoco ejecutar compose up desde otra copia con montajes distintos contra los nombres de la instalación de Luis: puede recrear contenedores aunque el volumen se conserve.

Migración existente, solo cuando corresponde y con autorización para el entorno elegido:

    powershell -NoProfile -ExecutionPolicy Bypass -File scripts/migrar-bd.ps1
    powershell -NoProfile -ExecutionPolicy Bypass -File scripts/migrar-bd.ps1 -Pruebas

El primer comando aplica V001 al entorno de desarrollo y el segundo a IT; no ejecutar ambos por rutina ni inventar que el script aplica automáticamente futuras migraciones. La inicialización del original ocurre únicamente sobre volumen vacío; no forzar reimportaciones.

## 5. Pruebas y evidencias

Desde aplicación, .env válido y Docker disponible:

    powershell -NoProfile -ExecutionPolicy Bypass -File scripts/probar.ps1
    if ($LASTEXITCODE -ne 0) { throw 'Pruebas fallidas: no integrar' }

Este script inicia el MySQL IT3326, aplica V001 allí, activa LA_MESA_MYSQL_IT/LA_MESA_DB_RULES y ejecuta Wrapper clean verify. No usar datos operativos para escribir fixtures. Algunas pruebas conservan datos exclusivamente en IT. Antes de clean, detener el JAR de esa carpeta si está reteniendo el archivo; no detener servicios ajenos.

La evidencia histórica del4/12 fue45 aprobadas,0fallos,0errores,0omitidas. Esta formalización no las repitió ni acredita resultados nuevos. Al desarrollar registrar resultado actual, entorno, commit y omisiones. No confundir validación SQL con caso completo UI/HTTP, ni "skipped" con "passed".

Verificación de referencias existente:

    powershell -NoProfile -ExecutionPolicy Bypass -File scripts/verificar-referencias.ps1

### Navegador opcional

El script existente es scripts/pruebas-ui.cjs y se ejecuta con node, no con npx playwright test. Usa Playwright Library y Chrome instalado. Node es herramienta de pruebas, no backend de La Mesa.

Si falta Playwright, instalarlo solo como herramienta externa autorizada, fuera de Git. Versión encontrada en la verificación histórica:1.62.1; conservarla para reproducir ese guion, no inferir que es versión obligatoria de la aplicación:

    $herramientasUi = Join-Path $env:LOCALAPPDATA 'LaMesa-UI'
    npm install --prefix $herramientasUi --no-save playwright@1.62.1
    if ($LASTEXITCODE -ne 0) { throw 'No se instaló la herramienta UI' }
    $env:PLAYWRIGHT_MODULE = Join-Path $herramientasUi 'node_modules\playwright'

Instalar Chrome estable si falta conforme a la política del equipo; el guion usa channel chrome. No cambiar a otro navegador o instalar un framework de pruebas nuevo para simular una ejecución aprobada. La distinción Library/runner y ejecución node están en la [documentación oficial](https://playwright.dev/docs/library).

Desde aplicación con IT ya iniciado por probar.ps1:

    powershell -NoProfile -ExecutionPolicy Bypass -File scripts/iniciar-app.ps1 -Pruebas -EnSegundoPlano
    curl.exe -i http://localhost:18082/estado/listo
    node scripts/pruebas-ui.cjs
    $resultadoUi = $LASTEXITCODE
    powershell -NoProfile -ExecutionPolicy Bypass -File scripts/detener-app.ps1 -Pruebas
    if ($resultadoUi -ne 0) { throw 'Pruebas UI fallidas' }

El guion usa .env de esa copia, buzón local y genera tmp/ui. Debe apuntar al backend IT18082/DB3326, no al8081 operativo. APP_URL permite especificar esa URL si se ha establecido otro valor en la terminal:

    $env:APP_URL = 'http://127.0.0.1:18082'

Establecerla ANTES de node si hay duda del entorno. No publicar .local-mail ni códigos, aunque sean de prueba. No afirmar SMTP real porque haya un .eml.

## 6. Crear progresivamente una rama HU

Ejemplo de Luis, desde la raíz Git, solo tras aprobación y autorización de crear la rama:

    git status --short --branch
    git fetch origin
    git switch dev
    git pull --ff-only origin dev
    git switch -c hu-03_consulta-disponibilidad
    git branch --show-current

Si hay cambios pendientes, no cambiar de rama ni descartarlos: identificar autor y coordinar preservación. Si la rama ya existe, no recrearla ni usar switch -C. Consultar su estado y trabajar solo en la rama asignada.

B05 se inicia antes de implementar dependencias; no abrir todas las ramas a la vez ni cambiar los nombres del plan. Nombres, propietarios, criterios y dependencias en la [matriz](Matriz-Propiedad-Archivos-La-Mesa.md#10-ramas-asignadas).

## 7. Revisar, confirmar y publicar el trabajo propio

Estos comandos son ejemplos de operaciones que requieren autorización del responsable; no son autorización automática para un agente:

    git branch --show-current
    git status --short
    git diff --check
    git diff --stat
    # Ejemplo HU-03: después de implementar y revisar estos archivos reales.
    # Completar únicamente con las rutas concretas de la tarea autorizada.
    git add -- 'FASE 6/La-Mesa/src/main/java/com/lamesa/controller/DisponibilidadController.java' 'FASE 6/La-Mesa/src/main/java/com/lamesa/service/DisponibilidadService.java' 'FASE 6/La-Mesa/src/main/java/com/lamesa/repository/DisponibilidadRepository.java'
    git diff --cached --check
    git diff --cached --stat
    git diff --cached --name-only
    git diff --cached
    git check-ignore -v -- 'FASE 6/La-Mesa/.env' 'FASE 6/La-Mesa/.local-mail/prueba.eml'
    git ls-files -- 'FASE 6/La-Mesa/.env' 'FASE 6/La-Mesa/.env.example'

Las rutas anteriores son un ejemplo de archivos futuros de B01, no archivos ya existentes ni una lista automática para todas las tareas. Añadir DTO, vistas y pruebas solo cuando correspondan al cambio real y estén revisados. No usar git add . ni git add -A ni el directorio completo de la aplicación. Para B05 documental, seleccionar exclusivamente los ocho documentos autorizados, cuando se autorice su staging.

Revisar que solo estén archivos de la tarea coordinada y ninguna credencial. No usar git add -f para sortear exclusiones. Abrir .env.example en el editor y comprobar marcadores, nunca pegar .env en chat/log.

Después de pruebas aprobadas e identidad propia:

    git commit -m "feat(hu-03): add availability search with capacity validation"
    git push --set-upstream origin hu-03_consulta-disponibilidad

No crear un commit vacío para aparentar aportación. Convenciones: feat(hu-XX),fix(hu-XX),test(hu-XX),docs,chore, con descripción inglesa. Documentación, comentarios explicativos y evidencias del equipo en español. Pequeños commits coherentes; no atribuir a otro integrante cambios que no hizo.

En GitHub abrir PR base dev, compare la rama HU. Incluir HU/Bxx, criterios, archivos compartidos coordinados, pruebas positivas/negativas, captura si corresponde, riesgos y dependencias. Solicitar al menos un revisor distinto, distribuyendo las solicitudes entre los tres según la regla del apartado 1. No autoaprobar ni dar por aprobada una solicitud sin respuesta expresa.

## 8. Actualizar una HU sin reescribir historial

Trabajar desde la raíz Git y con árbol limpio, tras autorizar actualización/integración:

    git fetch origin
    git switch hu-03_consulta-disponibilidad
    git status --short
    git log --left-right --oneline 'HEAD...@{upstream}'
    git merge --no-ff --no-commit origin/dev

El log con upstream aplica después del primer push; si todavía no hay upstream usar HEAD...origin/dev. Si merge informa "Already up to date", no inventar un commit. Si hay conflictos seguir §9. Si queda merge pendiente sin conflictos, revisar, ejecutar pruebas desde la aplicación y regresar a la raíz. Verificar antes de confirmar:

    git diff --name-only --diff-filter=U
    git diff --cached --check
    git rev-parse -q --verify MERGE_HEAD

Solo si no hay archivos en conflicto, las pruebas pasaron y MERGE_HEAD existe:

    git commit -m "chore: merge dev into availability branch"
    git push origin hu-03_consulta-disponibilidad

Si otro colaborador avanzó la rama propia y el push es rechazado, fetch/log y coordinar; no force push ni rebase. Mergear únicamente después de identificar esos cambios, preservando sus autores. Git permite actualizar con merge sin reescribir los commits; ver [manual de merge](https://git-scm.com/docs/git-merge).

## 9. Conflictos seguros

No empezar un merge sobre cambios locales ajenos. Durante un conflicto:

    git status
    git diff --name-only --diff-filter=U
    git diff --cc

Contactar al propietario según la matriz, revisar ambos cambios y editar el resultado acordado. No elegir automáticamente ours/theirs, borrar archivos ni reemplazar entero un servicio para hacer desaparecer marcas.

Para cada archivo resuelto coordinadamente:

    $archivoResuelto = Read-Host 'Ruta relativa del archivo resuelto y revisado'
    git add -- $archivoResuelto
    git diff --name-only --diff-filter=U
    git diff --cached --check

Con cero conflictos y pruebas aprobadas:

    git commit -m "chore: resolve coordinated integration conflicts"
    git push origin hu-03_consulta-disponibilidad

La rama del último ejemplo debe sustituirse por la HU realmente activa si no es la de disponibilidad; comprobar branch --show-current antes. No publicar accidentalmente una rama distinta.

Si hay que abandonar, git merge --abort solo se usa con autorización y cuando el merge comenzó limpio y no se introdujeron cambios ajenos posteriores; preservar primero cualquier trabajo adicional. No ejecutar reset --hard, clean -fd, restore . o checkout -- . para resolver conflictos. Un aborto no es un método para borrar trabajo de otro integrante.

## 10. Dependencias todavía no integradas y B03/B04

La regla normal es esperar a que el contrato o incremento necesario esté integrado en dev. Se puede preparar UI/DTO/pruebas sobre un contrato aprobado, sin declarar funcional un servicio ficticio ni integrar código que no compila.

Para creación y concurrencia, el gate es obligatorio: ninguna escritura se publica a dev/main si no conserva transacción, identidad/propiedad, triggers/validación SQL y ausencia de reservas parciales. No confiar en que "B04 lo arreglará después".

Decisión: preferir integración separada B03→dev y después B04→dev únicamente cuando B03 demuestre, con pruebas positivas/negativas y concurrencia aplicable, toda la seguridad necesaria por sí misma. B04 no puede ser una corrección futura imprescindible para hacer segura una B03 ya integrada. Si esa condición no se cumple, la integración conjunta es obligatoria. No se exige una integración conjunta cuando la separación ya es segura.

Procedimiento conjunto cuando B03 necesita B04 para su integración segura:

1. Andrés publica HU-04 y abre PR borrador a dev; sus commits siguen siendo suyos.
2. Luis crea HU-06 desde dev actualizada y, con coordinación explícita, incorpora la rama de Andrés mediante merge, no cherry-pick ni copia que oculte autoría.
3. Luis agrega su trabajo B04 y ejecuta el conjunto contra IT. El PR HU-06→dev identifica la dependencia y referencia el PR de Andrés.
4. Revisar el conjunto: Daniela revisa el resultado combinado; Luis revisa la parte de Andrés y Andrés la parte de Luis. Nadie autoaprueba sus propios cambios.
5. Integrar como una unidad segura por PR hacia dev. El PR de origen de Andrés queda referenciado como incluido/supersedido, después de comprobar ancestros; no fabricar commits adicionales para obligar a que ambos PR aparezcan fusionados por separado.
6. Si la evidencia demuestra que B03 es segura de forma independiente, usar preferentemente dos PR; conservar las referencias de dependencia y volver a verificar B04 sobre dev actualizada.

Comandos de la alternativa coordinada, solo con autorización y sin cambios pendientes:

    git fetch origin
    git switch dev
    git pull --ff-only origin dev
    git switch -c hu-06_prevencion-duplicados-overbooking
    git merge --no-ff --no-commit origin/hu-04_creacion-reservas

Resolver/revisar/probar antes de confirmar ese merge:

    git commit -m "chore: include reservation creation dependency for concurrency verification"
    git push --set-upstream origin hu-06_prevencion-duplicados-overbooking

Estos comandos incorporan commits reales preservando autores. La HU-06 nace de dev; integrar su dependencia no cambia el destino del PR: sigue siendo dev. No integrar directamente a main, usar una rama informal paralela o crear una segunda implementación de ReservaService. Registrar la estrategia elegida y su evidencia con los propietarios antes de usarla; no afirmar conformidad expresa de Andrés o Daniela sin obtenerla.

## 11. Integrar y entregar

El revisor asignado comprueba criterios, pruebas, identidad/propiedad, coordinación de archivos, secretos y compatibilidad. Usar el botón Create a merge commit del PR para conservar los commits y autores individuales. Las HU se integran progresivamente en dev con aprobación de otro integrante. Luis coordina revisión e integración en B17; las revisiones se distribuyen entre los tres y cada implementador corrige sus errores y coordina los conflictos de sus funcionalidades.

dev no se borra al integrarla a main. main conserva la línea base estable publicada durante el desarrollo. No abrir PR hacia main por cada HU ni por cada incremento: abrir un único PR final dev→main cuando todas las funcionalidades estén terminadas, integradas, probadas y documentadas, con evidencia del conjunto y aprobación de otro integrante. Solo una solicitud de entrega parcial del instructor permite adelantar una publicación, también por PR revisado y con alcance probado/documentado. No activar eliminación indiscriminada de ramas para tratar dev como descartable.

Después de integración comprobada, eliminar **solo** la HU acordada. Ejemplo, no ejecutar para main/dev:

    git fetch origin
    git switch dev
    git pull --ff-only origin dev
    git merge-base --is-ancestor origin/hu-03_consulta-disponibilidad origin/dev
    if ($LASTEXITCODE -ne 0) { throw 'No consta integración; conservar rama' }
    git branch -d hu-03_consulta-disponibilidad
    git push origin --delete hu-03_consulta-disponibilidad

Verificar el PR y que no existan commits posteriores antes de borrar. Si ya no está la rama remota, revisar el commit final de la HU y su inclusión en dev; no usar -D para forzar eliminación.

## 12. Protección de main/dev: instrucciones para el propietario

No se cambió ninguna configuración remota ni se comprobó el estado real de las protecciones existentes. El propietario debe inspeccionar reglas que ya tenga antes de duplicarlas.

Ruta documentada: Settings → Branches → Add classic branch protection rule. Crear reglas separadas para main y dev, si el plan y los permisos permiten administrarlas. Requerir PR, una aprobación y descartar aprobaciones obsoletas; exigir resolución de conversaciones. No habilitar force pushes ni deletions. [Procedimiento oficial](https://docs.github.com/en/repositories/configuring-branches-and-merges-in-your-repository/managing-protected-branches/managing-a-branch-protection-rule).

Aplicar restricciones también a administradores/bypass cuando esté disponible y sea acordado. Mantener Merge commits habilitado; no exigir linear history, pues se utilizarán Merge commits. No activar checks requeridos inexistentes. La disponibilidad de protección depende de visibilidad/plan; GitHub la ofrece para repositorios públicos Free y otros planes según sus reglas. [Alcance y opciones oficiales](https://docs.github.com/en/repositories/configuring-branches-and-merges-in-your-repository/managing-protected-branches/about-protected-branches).

No exigir CODEOWNERS, firmas, merge queue u otra característica que no se haya acordado o configurado. La matriz documental de propiedad no instala por sí sola una protección técnica.

## 13. CI: estado real y propuesta acotada

No se encontraron .github/workflows, Jenkinsfile, .gitlab-ci.yml ni azure-pipelines.yml versionados en main inspeccionada. Esto prueba ausencia de esa configuración en el código, no ausencia de cualquier servicio externo. No se consultaron/configuraron checks remotos; no se inventa un nombre de job obligatorio.

Una CI mínima puede repetir compilación/pruebas y detectar regresión antes de PR. Si el equipo la aprueba dentro de B17, Andrés prepara backend, Luis revisa técnicamente y Daniela documenta evidencias. Alcance posible: Java25/Wrapper, MySQL8.4 aislado, migración/pruebas con variables efímeras generadas sin publicar secretos. No H2 ni credenciales reales del equipo. Si no se aprueba su alcance, acordar o aplazar; revisión manual y logs sanitizados siguen siendo requisito.

No incorporar jobs/browser/carga/servicios pagos adicionales por defecto. Antes de convertir una comprobación en obligatoria, crearla mediante PR autorizado, ejecutarla realmente y luego el propietario seleccionará su nombre existente en la protección. Nada de eso se implementa ahora.

## 14. Comunicación y conformidad

La aceptación de contratos técnicos, propiedad y estrategia de integración se registra como decisión conjunta. No afirmar que el equipo ya firmó. Los criterios B01–B17, el orden y las ramas están en la [matriz](Matriz-Propiedad-Archivos-La-Mesa.md#8-criterios-particulares-b01b17).

Daniela tiene acceso a Figma según el contexto comunicado; coordina las17pantallas, variantes, colores/tipos/espaciados y comparte especificaciones dentro de B02/B15/B17. Cada implementador conserva su interfaz. Codex no comprobó acceso Figma en esta formalización: no afirmar que lo tiene. PDF corregido complementa, no reemplaza unilateralmente el diseño oficial.

Proveedor SMTP se decide en B14, no ahora; no bloquea tareas independientes. Fecha académica y disponibilidad semanal no están confirmadas: no se fijan fechas de calendario ni dedicación semanal ficticias.


## Privacidad documental

La planificación de cargas, estimaciones, porcentajes y justificaciones de esfuerzo es privada y se conserva fuera del repositorio. No incluirla en archivos versionados, títulos o cuerpos de commits, Pull Requests, issues ni otros recursos de GitHub. Antes de publicar, revisar también el contenido preparado en Git. Esta regla no altera autorías, contribuciones verificables, historial ni requisitos académicos exigidos por el instructor.

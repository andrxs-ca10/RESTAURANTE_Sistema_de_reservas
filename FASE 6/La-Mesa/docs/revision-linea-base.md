# Revisión de incorporación de la línea base

## Preparación local

Repositorio oficial: `andrxs-ca10/RESTAURANTE_Sistema_de_reservas`. Se clonó el historial completo, sin inicializar otro repositorio dentro del proyecto original. El Git que se descubre desde la carpeta original pertenece a `C:/Users/PC`; no se utilizó para agregar, confirmar o publicar archivos ni se modificó su configuración.

El clon independiente se preparó en `C:/Users/Public/Documents/La-Mesa-GitHub/RESTAURANTE_Sistema_de_reservas`. El avance se encuentra en `FASE 6/La-Mesa`. Esa carpeta no contiene `.git`; existe un solo repositorio en la raíz del clon, fuera de otro repositorio padre.

Base remota inspeccionada: `main`, commit `09aa11c282933bd9fd146f31b523a9f75819e779`. Se conservaron los doce archivos ya versionados, incluidas las fases anteriores y el README de raíz, además del historial. Las ramas remotas existentes `fase3-diagramas` y `fase4-base-de-datos` no se modificaron.

No había `dev` remota. Se preparó `dev` local desde esa base y luego `chore/linea-base-fase6` desde `dev`. Ambas apuntan todavía al commit base, porque no se autorizaron commits. La importación está preparada en el índice Git; no se hicieron push, merges, solicitudes de revisión ni cambios de configuración remota.

## Archivos y revisión de seguridad

Se copiaron 142 archivos públicos del avance: fuentes Java/vistas/estáticos y pruebas; SQL académico y migración; scripts; Maven Wrapper; Dockerfile y ambos Compose; documentación y referencias. Se añadieron protecciones Git y atributos que respetan los CRLF y saltos Markdown existentes sin reescribir fuentes, esta revisión, la guía de colaboración y el README de Fase 6. Solo en la copia se adaptaron la documentación de clonación y las exclusiones Git. El Wrapper Unix se prepara con permiso ejecutable. El código funcional, SQL, IAM, diseño, arquitectura y archivos originales se conservaron byte a byte.

La revisión se realiza sobre los blobs que efectivamente están en el índice Git: comparación con valores privados del `.env` original sin mostrarlos, códigos del buzón local, patrones de tokens/claves/URLs con credenciales, rutas sensibles y extracción de texto de PDF y XML DOCX. Se revisaron visualmente las seis capturas de las pantallas: no muestran contraseñas, códigos ni correos locales recibidos. Los nombres/correos ficticios del SQL académico y los valores sintéticos de pruebas no son credenciales locales utilizables.

El `.env.example` está incluido y sus contraseñas/secreto IAM son marcadores. No se incluye `.env`, correo `.eml`, códigos recibidos, claves privadas, credenciales SMTP, `target`, logs, temporales, `.m2`, `.tools`, `.vscode`, ZIP ni volcados privados. `.gitignore` protege esos elementos en la raíz y en la aplicación. Se conserva la documentación histórica de verificaciones anteriores con sus fechas; no representa una auditoría nueva de vulnerabilidades o del historial remoto completo.

La comprobación del índice y el detalle completo de archivos se guardan fuera del repositorio, en `../revision-local/revision-seguridad.json` y `../revision-local/archivos-preparados.txt`, relativos a la raíz Git. No contienen valores secretos. Resultado del índice preparado: **147 archivos nuevos y ningún archivo anterior modificado o eliminado; revisión de secretos sin hallazgos**. El informe externo contiene el resultado y alcance de la comprobación.

## Reproducción y límites de la comprobación

Se comprobó que están presentes las fuentes, el POM, ambos lanzadores y las propiedades de Maven Wrapper; todos los archivos COPY del Dockerfile; el SQL original, el script de usuario y V001 montados por Compose; los scripts y la documentación enlazada. El Wrapper es de tipo `only-script`: no requiere `maven-wrapper.jar`.

`docker compose config --quiet` y `docker compose build app` se ejecutaron desde `FASE 6/La-Mesa`, usando `--env-file` con la ruta privada del entorno original únicamente para resolver la configuración en memoria. No se copió ese archivo al clon ni se incorporaron secretos como argumentos de construcción. La imagen se construyó correctamente en la ruta con espacios. Se reutilizó la caché de Docker.

Las pruebas se ejecutan desde las fuentes copiadas mediante Maven Wrapper `clean verify`, con MySQL real de integración en 3326 y las mismas variables de prueba del script existente. Se usa la caché local de Maven en modo sin conexión; las credenciales se cargan en el proceso, no en un archivo de la copia. No se utiliza ni modifica la base operativa para estas pruebas. El contenedor de integración se inicia si estaba detenido y vuelve a su estado anterior al finalizar, sin recrearlo ni borrar su volumen.

Resultado de Maven: **BUILD SUCCESS; 45 pruebas, 0 fallos, 0 errores, 0 omisiones**. El JAR se generó en el `target/` de la copia y queda excluido de Git.

Los contenedores operativos no se recrean ni reinicializan durante esta incorporación. Para un integrante en otro computador, el README indica cómo generar su propio `.env` y ejecutar `docker compose up -d --build --wait --wait-timeout 180`. No se ejecutó una instalación sobre un volumen vacío en este equipo: se preservó deliberadamente la instalación existente. El preparador rechaza generar claves nuevas si detecta una instalación La Mesa sin su `.env`; esa protección debe respetarse.

Los logs de esta validación quedan únicamente en `../revision-local`, fuera de Git. Para revisar todos los archivos preparados ejecutar `git diff --cached --name-only`, y para comprobar espacios/errores del diff ejecutar `git diff --cached --check`.

## Publicación pendiente

Seguir [flujo-git.md](flujo-git.md): revisar el índice e identidad real, crear el commit de línea base, publicar `dev` y la rama técnica y abrir PR hacia `dev`. Solo tras revisión e integración se propone PR `dev → main`. Las doce ramas HU documentadas son propuestas, no aportes fabricados ni ramas ya creadas.

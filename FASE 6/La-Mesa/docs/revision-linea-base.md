# Revisión de incorporación de la línea base

## Preparación histórica de la línea base

Repositorio oficial: `andrxs-ca10/RESTAURANTE_Sistema_de_reservas`. Se clonó el historial completo, sin inicializar otro repositorio dentro del proyecto original. La preparación preservó la instalación original y evitó crear repositorios anidados.

Se preparó un clon independiente fuera de la instalación original. El avance se encuentra en `FASE 6/La-Mesa`. Esa carpeta no contiene `.git`; existe un solo repositorio en la raíz del clon, fuera de otro repositorio padre.

Base remota inspeccionada: `main`, commit `09aa11c282933bd9fd146f31b523a9f75819e779`. Se conservaron los doce archivos ya versionados, incluidas las fases anteriores y el README de raíz, además del historial. Las ramas remotas existentes `fase3-diagramas` y `fase4-base-de-datos` no se modificaron.

No había `dev` remota. Se preparó `dev` local desde esa base y luego `chore/linea-base-fase6` desde `dev`. En esa preparación inicial ambas apuntaban al commit base y la importación estaba en el índice; todavía no se habían realizado commits, push, merges ni cambios de configuración remota. La línea base fue publicada posteriormente mediante PR#3/#4; esos pasos iniciales no se repiten.

## Archivos y revisión de seguridad

Se copiaron 142 archivos públicos del avance: fuentes Java/vistas/estáticos y pruebas; SQL académico y migración; scripts; Maven Wrapper; Dockerfile y ambos Compose; documentación y referencias. Se añadieron protecciones Git y atributos que respetan los CRLF y saltos Markdown existentes sin reescribir fuentes, esta revisión, la guía de colaboración y el README de Fase 6. Solo en la copia se adaptaron la documentación de clonación y las exclusiones Git. El Wrapper Unix se prepara con permiso ejecutable. El código funcional, SQL, IAM, diseño, arquitectura y archivos originales se conservaron byte a byte.

Durante la preparación histórica, la revisión se realizó sobre los blobs presentes en el índice Git: comparación con valores privados del `.env` original sin mostrarlos, códigos del buzón local, patrones de tokens/claves/URLs con credenciales, rutas sensibles y extracción de texto de PDF y XML DOCX. Se revisaron visualmente las seis capturas de las pantallas: no muestran contraseñas, códigos ni correos locales recibidos. Los nombres/correos ficticios del SQL académico y los valores sintéticos de pruebas no son credenciales locales utilizables.

El `.env.example` está incluido y sus contraseñas/secreto IAM son marcadores. No se incluye `.env`, correo `.eml`, códigos recibidos, claves privadas, credenciales SMTP, `target`, logs, temporales, `.m2`, `.tools`, `.vscode`, ZIP ni volcados privados. `.gitignore` protege esos elementos en la raíz y en la aplicación. Se conserva la documentación histórica de verificaciones anteriores con sus fechas; no representa una auditoría nueva de vulnerabilidades o del historial remoto completo.

Resultado histórico del índice preparado: **147 archivos nuevos y ningún archivo anterior modificado o eliminado; revisión de secretos sin hallazgos**. Este resultado corresponde a la incorporación original y no acredita una nueva revisión del historial remoto.

## Reproducción y límites de la comprobación

Se comprobó que están presentes las fuentes, el POM, ambos lanzadores y las propiedades de Maven Wrapper; todos los archivos COPY del Dockerfile; el SQL original, el script de usuario y V001 montados por Compose; los scripts y la documentación enlazada. El Wrapper es de tipo `only-script`: no requiere `maven-wrapper.jar`.

`docker compose config --quiet` y `docker compose build app` se ejecutaron desde `FASE 6/La-Mesa`, usando `--env-file` con la ruta privada del entorno original únicamente para resolver la configuración en memoria. No se copió ese archivo al clon ni se incorporaron secretos como argumentos de construcción. La imagen se construyó correctamente en la ruta con espacios. Se reutilizó la caché de Docker.

Las pruebas históricas se ejecutaron desde las fuentes copiadas mediante Maven Wrapper `clean verify`, con MySQL real de integración en 3326 y las mismas variables de prueba del script existente. Se usa la caché local de Maven en modo sin conexión; las credenciales se cargan en el proceso, no en un archivo de la copia. No se utiliza ni modifica la base operativa para estas pruebas. El contenedor de integración se inicia si estaba detenido y vuelve a su estado anterior al finalizar, sin recrearlo ni borrar su volumen.

Resultado de Maven: **BUILD SUCCESS; 45 pruebas, 0 fallos, 0 errores, 0 omisiones**. El JAR se generó en el `target/` de la copia y queda excluido de Git.

Los contenedores operativos no se recrean ni reinicializan durante esta incorporación. Para un integrante en otro computador, el README indica cómo generar su propio `.env` y ejecutar `docker compose up -d --build --wait --wait-timeout 180`. No se ejecutó una instalación sobre un volumen vacío en este equipo: se preservó deliberadamente la instalación existente. El preparador rechaza generar claves nuevas si detecta una instalación La Mesa sin su `.env`; esa protección debe respetarse.

Los logs con información local no se versionan. Antes de publicar nuevos cambios, revisar el índice con `git diff --cached --name-only` y `git diff --cached --check`, además de inspeccionar su contenido.

## Estado posterior y flujo vigente

La línea base se publicó mediante PR#3/#4. Para el desarrollo pendiente seguir [la guía común](colaboracion/Guia-Trabajo-Colaborativo-La-Mesa.md): HU hacia dev con revisión de otro integrante y Merge commits. main conserva la línea base hasta un único PR final del conjunto terminado, integrado, probado y documentado; solo una solicitud de entrega parcial del instructor permite adelantar una publicación. Las ramas HU documentadas son propuestas, no aportes fabricados ni ramas creadas por esta preparación documental.

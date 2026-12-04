# Migraciones independientes

V001__recuperacion_acceso.sql implementa RF-20: recuperaciones_acceso, limites_recuperacion y migraciones_aplicadas. Es aditiva, versionada y conserva el original académico. También concede INSERT/UPDATE específicos a la cuenta web.

En una inicialización nueva se ejecuta después del original y de crear la_mesa_app. Para volúmenes ya inicializados se aplica con scripts/migrar-bd.ps1; -Pruebas selecciona el contenedor aislado. No se ejecutan migraciones desde peticiones HTTP ni con privilegios DDL en la aplicación.

CREATE TABLE IF NOT EXISTS permite reaplicación sin borrar datos, pero no repara silenciosamente estructuras distintas. Inspeccionar antes de aplicar y detenerse ante errores. No se borra ni reinicializa el volumen. Detalles en docs/base-de-datos.md.

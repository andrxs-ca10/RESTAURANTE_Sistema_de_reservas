# Entrega del avance Fase 6

El ZIP contiene fuentes, Maven Wrapper, configuración pública, scripts, SQL original, migración IAM, documentación y referencias académicas. No incluye el .env del autor, contraseñas reales, secretos IAM/SMTP, buzón de prueba, códigos recibidos, logs, cachés, datos de contenedores, target ni .git. Las evidencias resumidas de pruebas incluidas en docs no contienen credenciales.

## Ejecutar en otro computador

1. Extraer el ZIP en una **carpeta nueva**, sin sobrescribir una instalación existente.
2. Tener Java JDK 25 y Docker Desktop con contenedores Linux iniciado. Se necesita conexión a Internet para las descargas iniciales de imagen/dependencias; Maven global no es necesario.
3. Abrir una terminal PowerShell en la carpeta extraída y ejecutar:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/preparar-entorno.ps1
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/iniciar-bd.ps1
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/iniciar-app.ps1
```

El primer script genera claves criptográficamente aleatorias **en el computador receptor** y crea un .env privado. Si ese archivo ya existe, lo conserva. Si hay un contenedor/volumen La Mesa previo sin su .env, se detiene: hay que recuperar las credenciales originales, no cambiar datos ni claves por suposición. Si 3306 está ocupado, ejecutar la preparación con `-Puerto 3307` u otro libre antes de crear la nueva instalación.

La opción ExecutionPolicy se aplica solo al proceso de PowerShell invocado. No cambia la política persistente. No se instalan dependencias ni se detienen servicios ajenos automáticamente.

## Acceso y base de datos

Abrir http://localhost:8080. El receptor consulta sus propias claves en el .env que acaba de generar:

| Cuenta | Variable de contraseña |
| --- | --- |
| admin@restaurante.test | DEMO_ADMIN_PASSWORD |
| recepcion@restaurante.test | DEMO_RECEPCION_PASSWORD |
| ana.torres@correo.test | DEMO_CLIENTE_PASSWORD |

Para Workbench: Standard TCP/IP, host 127.0.0.1, puerto MYSQL_HOST_PORT de su .env, usuario la_mesa_app, contraseña DB_PASSWORD y esquema reservas_restaurante.

El perfil de desarrollo prepara solo los hashes ficticios originales; no sobrescribe contraseñas válidas. El SQL académico conserva sus datos ficticios y marcadores de hash, no claves de acceso reales del autor. La migración V001 es aditiva. El buzón .local-mail se creará localmente si el receptor prueba recuperación; no se incluye el del autor.

## Pruebas y detención

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/probar.ps1
```

Las pruebas usan el contenedor independiente la-mesa-mysql-it en 3326. Detener el backend con Ctrl+C antes de compilar con clean si se estaba usando un JAR. Para detener la BD conservando los datos:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/detener-bd.ps1
```

No usar eliminación de volúmenes para reinicializar. El resultado de 45 pruebas Java/MySQL y 45 comprobaciones de navegador documenta la ejecución del autor; no afirma que ya se hayan ejecutado en el computador receptor. El detalle del avance, límites y módulos pendientes está en README y docs/informe-etapas-2-3.md.

## Publicación posterior

Antes de publicar, conservar .env y .local-mail fuera de Git. No copiar credenciales a .env.example: esa plantilla lleva solo marcadores. Este empaquetado no realiza commits ni push.

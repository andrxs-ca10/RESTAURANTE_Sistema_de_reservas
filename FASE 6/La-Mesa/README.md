# La Mesa — Sistema de Reservas de Restaurante

Proyecto Integrador SENA · ADSO 3239137 · Grupo 2.

En el repositorio oficial, abrir esta aplicación desde `FASE 6/La-Mesa`. La línea base técnica fue publicada mediante PR#3/#4; consultar [ramas, contribuciones y Pull Requests](docs/flujo-git.md) y [revisión histórica de incorporación](docs/revision-linea-base.md).

Para ejecutar una copia del avance sin las credenciales del autor, seguir [las instrucciones de entrega](docs/entrega-avance.md). El script `scripts/preparar-entorno.ps1` genera un .env nuevo solo cuando no existe; conserva las configuraciones privadas existentes.

**Validación integrada final:** **365 pruebas aprobadas, 0 fallidas/errores/omitidas**, incluidas **37 HTTP**; se conservan las 364 anteriores. Docker saludable y recorrido breve de visitante, cliente, recepción y administración. Reutilizadas 132 medidas visuales y evidencia B17 de Laura; B14 cuenta con recepción SMTP externa documentada por su autora y confirmada por el titular. Consultar [resultados y límites definitivos](docs/entrega-validacion-definitiva.md), [matriz de las 12 HU y 17 pantallas](docs/cierre-b04-b17.md), [manual de usuario](docs/manual-usuario.md) y [SMTP](docs/verificacion-smtp.md). Pendientes: revisión humana del PR y aceptación visual/accesible con sus límites; B04/B17 no se declaran formalmente terminadas. Main y datos operativos conservados.

## Abrir la aplicación

URL de desarrollo: **http://localhost:8080**. El informe de ejecución está en [informe de etapas 2 y 3](docs/informe-etapas-2-3.md).

Credenciales de demostración: consultar **.env local**, sin compartirlo ni versionarlo:

| Cuenta | Contraseña local |
| --- | --- |
| admin@restaurante.test | DEMO_ADMIN_PASSWORD |
| recepcion@restaurante.test | DEMO_RECEPCION_PASSWORD |
| ana.torres@correo.test | DEMO_CLIENTE_PASSWORD |

No hay claves predeterminadas en el código. El inicializador exclusivo de dev prepara únicamente los marcadores ficticios originales; nunca sobrescribe hashes válidos.

## Ejecutar todo con Docker Compose

Con Docker Desktop iniciado y el `.env` privado ya configurado:

```powershell
docker compose up -d --build --wait --wait-timeout 180
docker compose ps
```

Abrir **http://localhost:8081**. Compose construye Spring Boot con Java 25 y Maven Wrapper, espera a que MySQL esté saludable y conecta la aplicación a `mysql:3306` por la red interna. No requiere Java ni Maven instalados en el equipo anfitrión. `APP_HOST_PORT` permite cambiar el puerto publicado; el valor predeterminado es 8081 para conservar 8080 para VS Code.

Para detener ambos servicios conservando los datos:

```powershell
docker compose stop app mysql
```

La imagen no incluye `.env`; las variables privadas se proporcionan al ejecutar el contenedor. La salida de correo local del contenedor se conserva en el volumen privado `la-mesa-app-mail-data`. Ver [instalación y ejecución Docker](docs/docker.md) para preparar una copia nueva, revisar el estado y acceder a esos correos.

## Iniciar desde Visual Studio Code

Requisitos comprobados: JDK 25.0.4.1, Docker Desktop funcionando y Compose 5.3.1. Maven global no es necesario; Wrapper fija 3.9.11 y su SHA-256. Spring Boot 4.2.0, MVC, JDBC/JdbcTemplate, Security, Thymeleaf, Validation y Mail; ZXing para comprobantes QR protegidos. No se usa H2, ORM ni backend Node.js.

Desde la terminal PowerShell de La-Mesa:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/iniciar-bd.ps1
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/iniciar-app.ps1
```

La política de este equipo bloquea `.ps1`; la opción anterior se limita al proceso invocado y no cambia la política persistente. El script carga las variables necesarias desde .env sin imprimirlas. Docker Compose lee .env por su cuenta; Spring Boot no lo carga automáticamente. La contraseña root no se entrega al proceso Java.

Si la aplicación ya fue dejada en segundo plano, detenerla antes de ejecutar otra instancia o compilar con clean:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/detener-app.ps1
```

Para iniciarla usando el JAR ya compilado:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/iniciar-app.ps1 -EnSegundoPlano
```

Consultar diagnósticos:

```powershell
curl.exe -i http://localhost:8080/estado/vivo
curl.exe -i http://localhost:8080/estado/listo
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/verificar-bd.ps1
```

Ambos endpoints devuelven 200 cuando el proceso y MySQL están disponibles. El perfil sin-bd continúa exclusivamente como diagnóstico: listo devuelve 503 y no habilita IAM.

## Detener

Si se inició en primer plano, Ctrl+C detiene Java. Para la instancia en segundo plano y la BD:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/detener-app.ps1
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/detener-bd.ps1
```

La base conserva `la-mesa-mysql-data`. No usar down -v, prune ni eliminar volúmenes para reinicializar.

## Pruebas y compilación

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/probar.ps1
```

Este script inicia un segundo contenedor identificado `la-mesa-mysql-it`, en 127.0.0.1:3326, aplica V001 allí y ejecuta **Maven Wrapper clean verify**. La base operativa 3306 no recibe datos de esas pruebas. Resultado definitivo del 10/12/2026: **365 aprobadas, 0 fallidas, 0 errores y 0 omitidas**, incluidas 37 HTTP. JAR: `target/la-mesa-0.1.0-SNAPSHOT.jar`.

La validación visual reutiliza 132 medidas (22 estados × 6 anchos) de la revisión local y 66 medidas históricas aportadas en B17 por Laura, con procedencias y solapamientos separados en [validación definitiva](docs/entrega-validacion-definitiva.md). Es automatización de pruebas, no un backend JavaScript ni una dependencia de la aplicación. Instrucciones y límites de accesibilidad en [pruebas](docs/pruebas.md).

## MySQL Workbench

| Campo | Valor |
| --- | --- |
| Connection Name | La Mesa |
| Method | Standard TCP/IP |
| Hostname | 127.0.0.1 |
| Port | 3306 |
| Username | la_mesa_app |
| Password | DB_PASSWORD o MYSQL_APP_PASSWORD en .env local |
| Default Schema | reservas_restaurante |

Root no es el usuario habitual. Los triggers se inspeccionan con el script de diagnóstico, sin conceder TRIGGER al usuario web. Ver [Docker](docs/docker.md).

## Recuperación local y SMTP

En desarrollo `mysql,dev`, el correo se representa en **.local-mail/**, fuera del árbol web y excluido de Git. Abrir el archivo .eml más reciente correspondiente al correo solicitado; el código no aparece en logs ni chat. Esto permite probar recuperación sin afirmar entrega de correos reales.

Para SMTP configurar las variables de .env.example y el modo smtp. Producción debe usar mysql,prod y HTTPS; ese perfil fuerza cookies Secure y SMTP, y bloquea la salida local y el inicializador demo. La [evidencia B14](docs/verificacion-smtp.md) documenta recepción externa Gmail confirmada por el titular; esta integración no repite envíos ni afirma recepción independiente. Las pruebas oficiales y el arranque con `-Pruebas` fuerzan correo local y vacían credenciales SMTP solo en su proceso.

## Consulta de disponibilidad B01

Con el perfil `mysql` y una cuenta autorizada, abrir `/disponibilidad` para consultar fecha, intervalo y personas. La pantalla 06 usa MySQL real y muestra un resumen o resultado vacío. La selección gráfica 07/07B continúa al formulario B03 conservando mesa y criterios; solo el POST autorizado y transaccional crea la reserva y redirige al comprobante propio. La selección no garantiza disponibilidad al confirmar.

Contratos de datos, reglas y resultados de pruebas en [consulta de disponibilidad](docs/consulta-disponibilidad.md).

## Documentación y fuentes

- [Manual de usuario](docs/manual-usuario.md) y [validación UI B17](docs/b17-validacion-ui.md).
- [Plan actualizado](docs/plan-desarrollo.md), [trazabilidad](docs/trazabilidad.md), [arquitectura](docs/arquitectura.md).
- [Docker](docs/docker.md), [base de datos](docs/base-de-datos.md), [IAM](docs/iam.md), [seguridad](docs/seguridad.md).
- [Resultados y pendientes](docs/pruebas.md), [inventario](docs/inventario-entrega.md), [fuentes](docs/analisis-fuentes.md).
- [Repositorio oficial](https://github.com/andrxs-ca10/RESTAURANTE_Sistema_de_reservas/tree/main).
- [Diseño Figma](https://www.figma.com/design/9tGeDbUiONlMmT0u7ZmVQb/Fase-5---Sistema-de-Reservas-de-Restaurante?node-id=91-4461).
- [Prototipo oficial](https://www.figma.com/proto/9tGeDbUiONlMmT0u7ZmVQb/Fase-5---Sistema-de-Reservas-de-Restaurante?node-id=4-2&page-id=0%3A1&starting-point-node-id=4%3A2).

Los doce originales permanecen intactos. El contraste usa el PDF corregido, B15 y la lectura pública de M07B; el conector Figma requiere acceso de edición que no estuvo disponible. No se declara fidelidad exhaustiva a Figma, certificación WCAG ni disponibilidad productiva demostrada. La validación definitiva distingue las pruebas actuales de las evidencias históricas y documenta las limitaciones reales de accesibilidad y compatibilidad.


## Acuerdos de colaboración

Consultar la [guía común](docs/colaboracion/Guia-Trabajo-Colaborativo-La-Mesa.md), los [contratos técnicos](docs/colaboracion/Contratos-Tecnicos-La-Mesa.md) y la [matriz de propiedad](docs/colaboracion/Matriz-Propiedad-Archivos-La-Mesa.md). Los [criterios B01–B17 y ramas asignadas](docs/colaboracion/Matriz-Propiedad-Archivos-La-Mesa.md#8-criterios-particulares-b01b17) están en la matriz; las [instrucciones Codex](../../AGENTS.md) rigen el trabajo autorizado. Los contratos requieren conformidad técnica conjunta; no se declaran implementados ni aprobados por los compañeros por aparecer en la documentación.

Las estimaciones y la planificación de cargas se conservan fuera del repositorio. No incluirlas en commits, Pull Requests, issues ni documentos públicos. Esta separación conserva las contribuciones verificables y las fuentes académicas.

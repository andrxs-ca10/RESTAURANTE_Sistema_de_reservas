# Manual de usuario — La Mesa

La Mesa es el sistema de reservas del restaurante. Tiene tres tipos de cuenta: **cliente**, **recepcionista** y **administrador**. Cada persona ve solo las funciones que su cuenta permite. Para instalar y ejecutar la aplicación, consulta el [README](../README.md).

> Las capturas usan datos ficticios de demostración.

## 1. Acceso

| Necesito… | Qué hacer |
|---|---|
| Crear una cuenta | En el inicio, pulsa **Crear cuenta**. Escribe nombre, teléfono, correo y una contraseña con 8 caracteres o más que incluya mayúscula, minúscula, número y símbolo; la lista de requisitos se marca mientras escribes. Al terminar vuelves al inicio de sesión con un aviso de cuenta creada. Las cuentas nuevas siempre son de cliente. |
| Iniciar sesión | Escribe tu correo y tu contraseña y pulsa **Ingresar**. Llegas a tu portal según tu tipo de cuenta. Tras varios intentos fallidos la cuenta se bloquea temporalmente. |
| Recuperar la contraseña | En el inicio de sesión, pulsa **¿Olvidaste tu contraseña?** y sigue los 4 pasos: 1) escribe tu correo; 2) escribe el código de 6 dígitos que llega a tu correo (es temporal); 3) crea la nueva contraseña; 4) confirmación. Por seguridad, el sistema no indica si un correo está registrado. |
| Salir | Pulsa **Cerrar sesión** en la parte superior. |
| Cambiar mis datos | En tu portal, entra en **Mi perfil**, corrige nombre, correo o teléfono y pulsa **Guardar cambios**. El correo y el teléfono no pueden estar en uso por otra cuenta. |

## 2. Cliente

### 2.1 Mi portal (05)
Muestra tu **próxima reserva** (código, fecha, horario, mesa, personas y estado), con **Ver detalle** y **Ver comprobante**, y accesos a **Buscar mesa**, **Mis reservas**, **Notificaciones** y **Mi perfil**. Si no tienes reservas próximas, lo indica.

### 2.2 Reservar una mesa (06 → 07 → 08 → 08B)
1. **Buscar mesa (06):** elige la fecha, la hora de inicio y de fin, y el número de personas. Pulsa **Buscar mesas disponibles**. El sistema verifica el horario de atención, la anticipación mínima y la capacidad.
2. **Elegir mesa (07):** aparecen solo las mesas libres para ese horario. Puedes verlas en **Lista** o en **Plano** (agrupadas por zona). Elige una mesa y pulsa **Continuar con Mesa N**; en móvil aparece el resumen compacto con **Continuar** sobre la navegación inferior. Con **Cambiar búsqueda** modificas los datos sin empezar de nuevo.

   ![Selección de mesa](evidencias/ui/resultados-continuar-1440.png)

   > Elegir una mesa **no la reserva ni la bloquea**. Otra persona podría reservarla antes de que confirmes.
3. **Confirmar (08):** revisa el resumen y pulsa **Confirmar reserva**. El sistema vuelve a comprobar la disponibilidad. Si la mesa ya no está libre, verás un mensaje y la reserva **no** se crea; vuelve a elegir mesa.
4. **Comprobante (08B):** muestra el código único (por ejemplo `RES-AAAAMMDD-00001`) y un **código QR**. Presenta el código o el QR al llegar al restaurante. El QR solo contiene el código de la reserva.

   ![Comprobante con QR](evidencias/ui/comprobante-390.png)

### 2.3 Notificaciones (05B)
En **Notificaciones** ves el aviso de cada reserva registrada, con enlaces a su comprobante y a su detalle. El estado indica qué pasó con el correo: **Correo enviado** (el servidor de correo lo aceptó), **Correo no enviado** o **Envío pendiente de confirmación**. No indica si lo leíste.

![Notificaciones](evidencias/ui/notificaciones-390.png)

### 2.4 Mis reservas e historial (09)
Lista todas tus reservas, de la más reciente a la más antigua, con código, fecha, hora, mesa, personas y estado (**Pendiente**, **Confirmada**, **Cancelada** o **Finalizada**). Cada fila tiene **Ver detalle** y **Comprobante**, y **Modificar** si la reserva está activa. En el teléfono, cada reserva aparece como una tarjeta.

### 2.5 Modificar una reserva (10 → 10B)
Solo se pueden modificar las reservas **Pendientes** o **Confirmadas**. Desde el detalle o el historial, pulsa **Modificar**.
1. **Nueva fecha y horario:** cambia los datos y pulsa **Ver mesas para estos datos**.
2. **Mesa y confirmación:** elige **Mantener mesa actual** u otra mesa disponible y pulsa **Guardar cambios**.

![Modificar reserva](evidencias/ui/editar-reserva-768.png)

Al guardar, el sistema vuelve a verificar la disponibilidad, la capacidad y la anticipación. Si todo es correcto, el detalle muestra **Reserva modificada** y **el código se conserva**.

![Reserva modificada](evidencias/ui/detalle-modificada-390.png)

### 2.6 Cancelar una reserva
En el detalle de una reserva activa, pulsa **Cancelar reserva**, lee el aviso y confirma con **Sí, cancelar reserva**. La reserva queda **Cancelada** en tu historial y no se puede reactivar; si la necesitas otra vez, crea una nueva. El horario queda libre para otros clientes. No hay penalizaciones.

![Confirmar cancelación](evidencias/ui/confirmar-cancelacion-390.png)

### 2.7 Mensajes frecuentes
| Mensaje | Qué significa |
|---|---|
| Fuera del horario o de la anticipación mínima | El restaurante no admite ese intervalo; elige otra hora o fecha. |
| «No hay mesas disponibles» | No hay mesas libres con esa capacidad; usa **Cambiar búsqueda**. |
| «No se pudo completar la reserva con los datos o la disponibilidad actuales» | Otra persona ocupó la mesa o cambió una condición; vuelve a elegir. |
| Página no encontrada | La reserva no existe o no es tuya. |
| Acceso no autorizado | Tu cuenta no tiene permiso para esa función. |

## 3. Recepción

Tras iniciar sesión, el recepcionista llega a **Reservas del día**: filtra por fecha y estado, abre el detalle de una reserva y la **confirma** o la **reubica** en otra mesa compatible. Desde el menú lateral también se accede a **Gestión de mesas** (alta y edición, con número único y capacidad positiva) y a **Buscar clientes** (por nombre, teléfono o correo).

![Panel de recepción](evidencias/ui/recepcion-panel-1440.png)

Detalle técnico y límites: [panel de recepción](b07-panel-recepcion.md), [gestión de mesas](b06-gestion-mesas.md) y [búsqueda de clientes](b08-busqueda-clientes.md).

## 4. Administración

El administrador gestiona **Usuarios** (un rol por cuenta; activar o inactivar sin borrar el historial), **Roles y permisos** (cada cambio se revisa antes de confirmarlo y cierra las sesiones afectadas) y el **Registro de cambios** (quién cambió qué y cuándo).

![Roles y permisos](evidencias/ui/admin-permisos-1440.png)

Detalle técnico: [roles y permisos](b09-roles-permisos.md) e [IAM](iam.md).

## 5. Más información
- Estado de la integración y verificación: [cierre B04/B17](cierre-b04-b17.md), [entrega técnica](entrega-integracion-final.md) y [validación UI B17](b17-validacion-ui.md).
- Guías de cada función del cliente: [historial](historial-reservas.md), [resultados y selección](resultados-seleccion-mesas.md), [comprobante QR](comprobante-qr.md), [notificaciones](notificaciones-reserva.md), [modificar y cancelar](gestion-reservas.md) y [correo externo](verificacion-smtp.md).

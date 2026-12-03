-- =====================================================================
-- Sistema de Reservas de Restaurante - Fase 4: Base de datos
-- Motor: MySQL 8.0.16 o superior   |   Proyecto Integrador SENA 2026
-- Uso:   mysql -u root -p < fase4_reservas_restaurante_mysql.sql
-- Coherente con el documento Fase 4 corregido (tablas en plural, un rol por usuario).
-- =====================================================================

-- Instalacion solo en una base NUEVA. Si ya existe, CREATE DATABASE falla.
-- Detener la ejecucion ante errores; no usar mysql --force. No se borra informacion.
CREATE DATABASE reservas_restaurante CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
USE reservas_restaurante;

-- =====================================================================
-- 1. TABLAS
--    EstadoMesa y EstadoReserva (diagrama de clases) son columnas ENUM.
-- =====================================================================

-- Seguridad: roles, permisos y usuarios (HU-08, HU-09, RF-13, RF-15)
-- Nomenclatura (Fase 4): tablas en PLURAL, columnas en singular.
CREATE TABLE roles (
    id_rol  INT          NOT NULL AUTO_INCREMENT,
    nombre  VARCHAR(30)  NOT NULL,
    CONSTRAINT pk_roles        PRIMARY KEY (id_rol),
    CONSTRAINT uq_roles_nombre UNIQUE (nombre)
) ENGINE=InnoDB;

CREATE TABLE permisos (
    id_permiso   INT          NOT NULL AUTO_INCREMENT,
    nombre       VARCHAR(60)  NOT NULL,
    descripcion  VARCHAR(200) NULL,
    CONSTRAINT pk_permisos        PRIMARY KEY (id_permiso),
    CONSTRAINT uq_permisos_nombre UNIQUE (nombre)
) ENGINE=InnoDB;

-- Tabla intermedia N:M. Revocar explicitamente antes de borrar roles/permisos:
-- las cascadas no disparan triggers de auditoria en MySQL 8.0.
CREATE TABLE roles_permisos (
    id_rol      INT NOT NULL,
    id_permiso  INT NOT NULL,
    CONSTRAINT pk_roles_permisos PRIMARY KEY (id_rol, id_permiso),
    CONSTRAINT fk_rolesperm_rol     FOREIGN KEY (id_rol)     REFERENCES roles(id_rol)         ON UPDATE RESTRICT ON DELETE RESTRICT,
    CONSTRAINT fk_rolesperm_permiso FOREIGN KEY (id_permiso) REFERENCES permisos(id_permiso) ON UPDATE RESTRICT ON DELETE RESTRICT
) ENGINE=InnoDB;

-- Un usuario tiene un unico rol (H-1, RF-15, RN-13): usuarios.id_rol.
-- Soft delete (D-9, HU-11, RN-08): estado INACTIVO; los usuarios no se borran fisicamente.
CREATE TABLE usuarios (
    id_usuario        INT               NOT NULL AUTO_INCREMENT,
    nombre            VARCHAR(100)      NOT NULL,
    correo            VARCHAR(120)      NOT NULL,
    telefono          VARCHAR(20)       NOT NULL,
    contrasena_hash   VARCHAR(255)      NOT NULL,
    intentos_fallidos SMALLINT UNSIGNED NOT NULL DEFAULT 0,
    bloqueado_hasta   DATETIME          NULL,
    estado            ENUM('ACTIVO', 'INACTIVO') NOT NULL DEFAULT 'ACTIVO',
    fecha_registro    DATE              NOT NULL DEFAULT (CURRENT_DATE),
    id_rol            INT               NOT NULL,
    CONSTRAINT pk_usuarios          PRIMARY KEY (id_usuario),
    CONSTRAINT uq_usuarios_correo   UNIQUE (correo),                         -- RN-04, RN-14
    CONSTRAINT uq_usuarios_telefono UNIQUE (telefono),                       -- RN-04, RN-14
    CONSTRAINT fk_usuarios_rol      FOREIGN KEY (id_rol) REFERENCES roles(id_rol) ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT ck_usuarios_estado CHECK (estado IN ('ACTIVO', 'INACTIVO')),
    CONSTRAINT ck_usuarios_nombre   CHECK (CHAR_LENGTH(TRIM(nombre)) > 0),
    CONSTRAINT ck_usuarios_correo   CHECK (correo REGEXP '^[^@ ]+@[^@ ]+[.][^@ ]+$'),
    CONSTRAINT ck_usuarios_telefono CHECK (CHAR_LENGTH(telefono) BETWEEN 7 AND 20 AND telefono REGEXP '^[0-9+() -]+$')
) ENGINE=InnoDB;

-- Auditoria de cambios de rol/permiso (RN-12, RF-14)
CREATE TABLE registros_cambio (
    id_registro             INT          NOT NULL AUTO_INCREMENT,
    id_usuario_responsable  INT          NOT NULL,
    id_usuario_afectado     INT          NULL,
    descripcion             VARCHAR(300) NOT NULL,
    fecha_hora              DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_registros_cambio PRIMARY KEY (id_registro),
    CONSTRAINT fk_regcambio_resp  FOREIGN KEY (id_usuario_responsable) REFERENCES usuarios(id_usuario) ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT fk_regcambio_afect FOREIGN KEY (id_usuario_afectado)    REFERENCES usuarios(id_usuario) ON UPDATE CASCADE ON DELETE SET NULL
) ENGINE=InnoDB;

-- Parametros del restaurante (RN-05, RN-06). Una sola fila (id = 1).
CREATE TABLE configuraciones_restaurante (
    id_configuracion              TINYINT  NOT NULL DEFAULT 1,
    anticipacion_minima_minutos   INT      NOT NULL DEFAULT 60,
    estado_inicial_reserva        ENUM('PENDIENTE', 'CONFIRMADA') NOT NULL DEFAULT 'PENDIENTE',
    horario_apertura              TIME     NOT NULL DEFAULT '11:00:00',
    horario_cierre                TIME     NOT NULL DEFAULT '22:00:00',
    CONSTRAINT pk_configuraciones_restaurante PRIMARY KEY (id_configuracion),
    CONSTRAINT ck_config_fila_unica   CHECK (id_configuracion = 1),
    CONSTRAINT ck_config_anticipacion CHECK (anticipacion_minima_minutos >= 0),
    CONSTRAINT ck_config_horario      CHECK (horario_apertura >= '00:00:00' AND horario_cierre <= '23:59:59' AND horario_cierre > horario_apertura),
    CONSTRAINT ck_config_estado CHECK (estado_inicial_reserva IN ('PENDIENTE', 'CONFIRMADA'))
) ENGINE=InnoDB;

-- Mesas (HU-02, RF-02, RN-03). INACTIVA y MANTENIMIENTO = fuera de servicio (H-9).
CREATE TABLE mesas (
    id_mesa    INT          NOT NULL AUTO_INCREMENT,
    numero     INT          NOT NULL,
    capacidad  INT          NOT NULL,
    ubicacion  VARCHAR(50)  NOT NULL,
    estado     ENUM('LIBRE', 'RESERVADA', 'OCUPADA', 'INACTIVA', 'MANTENIMIENTO') NOT NULL DEFAULT 'LIBRE',
    CONSTRAINT pk_mesas           PRIMARY KEY (id_mesa),
    CONSTRAINT uq_mesas_numero    UNIQUE (numero),                           -- RN-03
    CONSTRAINT ck_mesas_estado CHECK (estado IN ('LIBRE', 'RESERVADA', 'OCUPADA', 'INACTIVA', 'MANTENIMIENTO')),
    CONSTRAINT ck_mesas_numero    CHECK (numero > 0),
    CONSTRAINT ck_mesas_capacidad CHECK (capacidad > 0)                      -- HU-02
) ENGINE=InnoDB;

-- Contador para el codigo unico de reserva (MySQL no tiene SEQUENCE). Tabla auxiliar de una fila.
CREATE TABLE secuencias_reserva (
    id_secuencia  TINYINT NOT NULL DEFAULT 1,
    ultimo        INT     NOT NULL DEFAULT 0,
    CONSTRAINT pk_secuencias_reserva PRIMARY KEY (id_secuencia),
    CONSTRAINT ck_secuencias_unica   CHECK (id_secuencia = 1),
    CONSTRAINT ck_secuencias_ultimo CHECK (ultimo >= 0)
) ENGINE=InnoDB;

-- Reservas (HU-04, HU-06, HU-07, RF-04 a RF-12)
-- El cruce de horarios (RN-01 / RF-09 / RF-10 / RNF-04) lo controla el trigger
-- trg_reserva_bi / trg_reserva_bu, que bloquea la mesa antes de validar.
CREATE TABLE reservas (
    id_reserva       INT          NOT NULL AUTO_INCREMENT,
    codigo_unico     VARCHAR(25)  NOT NULL DEFAULT '',
    id_cliente       INT          NOT NULL,
    id_mesa          INT          NOT NULL,
    fecha            DATE         NOT NULL,
    hora_inicio      TIME         NOT NULL,
    hora_fin         TIME         NOT NULL,
    numero_personas  INT          NOT NULL,
    -- Sin DEFAULT fijo: si no se informa, trg_reserva_bi asigna configuraciones_restaurante.estado_inicial_reserva (RN-06).
    -- Nunca queda NULL: el trigger lo completa y ck_reservas_estado lo exige.
    estado           ENUM('PENDIENTE', 'CONFIRMADA', 'CANCELADA', 'FINALIZADA') NULL DEFAULT NULL,
    fecha_creacion   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_reservas          PRIMARY KEY (id_reserva),
    CONSTRAINT uq_reservas_codigo   UNIQUE (codigo_unico),                   -- RF-05
    CONSTRAINT fk_reservas_cliente  FOREIGN KEY (id_cliente) REFERENCES usuarios(id_usuario) ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT fk_reservas_mesa     FOREIGN KEY (id_mesa)    REFERENCES mesas(id_mesa)       ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT ck_reservas_horas    CHECK (hora_fin > hora_inicio),
    CONSTRAINT ck_reservas_personas CHECK (numero_personas > 0),
    CONSTRAINT ck_reservas_estado   CHECK (estado IS NOT NULL AND estado IN ('PENDIENTE', 'CONFIRMADA', 'CANCELADA', 'FINALIZADA'))
) ENGINE=InnoDB;

-- Notificaciones (RF-06). Composicion 1 a 0..1 con Reserva (CASCADE permitido: composicion).
CREATE TABLE notificaciones (
    id_notificacion  INT          NOT NULL AUTO_INCREMENT,
    id_reserva       INT          NOT NULL,
    tipo             VARCHAR(30)  NOT NULL,
    mensaje          VARCHAR(300) NOT NULL,
    fecha_envio      DATETIME     NULL,
    estado_envio     ENUM('PENDIENTE', 'ENVIADA', 'FALLIDA') NOT NULL DEFAULT 'PENDIENTE',
    CONSTRAINT pk_notificaciones         PRIMARY KEY (id_notificacion),
    CONSTRAINT ck_notificaciones_estado CHECK (estado_envio IN ('PENDIENTE', 'ENVIADA', 'FALLIDA')),
    CONSTRAINT uq_notificaciones_reserva UNIQUE (id_reserva),
    CONSTRAINT fk_notif_reserva          FOREIGN KEY (id_reserva) REFERENCES reservas(id_reserva) ON UPDATE CASCADE ON DELETE CASCADE
) ENGINE=InnoDB;

-- Indices de apoyo a las consultas frecuentes
CREATE INDEX ix_reservas_mesa_fecha    ON reservas (id_mesa, fecha, estado);   -- validacion de cruces
CREATE INDEX ix_reservas_cliente       ON reservas (id_cliente, fecha);        -- HU-11
CREATE INDEX ix_reservas_fecha_estado  ON reservas (fecha, estado);            -- HU-05
CREATE INDEX ix_usuarios_nombre        ON usuarios (nombre);                   -- HU-12
CREATE INDEX ix_registros_cambio_fecha ON registros_cambio (fecha_hora);

-- =====================================================================
-- 2. REGLAS DE NEGOCIO EN PROCEDIMIENTOS Y TRIGGERS
-- =====================================================================
DELIMITER $$

-- 2.1 Validacion comun de una reserva: RN-01, RN-02, RN-05, RN-10, horario.
--     Primero bloquea la fila de la mesa (FOR UPDATE): si dos solicitudes llegan
--     al mismo tiempo por la misma mesa, la segunda espera a que la primera
--     termine y entonces ve su reserva (RF-10, RNF-04).
CREATE PROCEDURE sp_validar_reserva(
    IN p_id_reserva INT, IN p_id_cliente INT, IN p_id_mesa INT, IN p_fecha DATE,
    IN p_hora_inicio TIME, IN p_hora_fin TIME, IN p_personas INT,
    IN p_estado VARCHAR(12), IN p_revisar_horario BOOLEAN)
BEGIN
    DECLARE v_cap     INT;
    DECLARE v_rol_cli VARCHAR(30);
    DECLARE v_ant     INT;
    DECLARE v_ap      TIME;
    DECLARE v_ci      TIME;
    DECLARE v_cruces  INT;
    DECLARE v_est_mesa VARCHAR(15);
    DECLARE v_est_cli  VARCHAR(10);

    SELECT capacidad, estado INTO v_cap, v_est_mesa FROM mesas WHERE id_mesa = p_id_mesa FOR UPDATE;
    IF v_cap IS NULL THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'La mesa indicada no existe';
    END IF;

    IF p_fecha IS NULL OR p_hora_inicio IS NULL OR p_hora_fin IS NULL
       OR p_personas IS NULL OR p_personas <= 0 OR p_hora_fin <= p_hora_inicio THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Fecha, intervalo o numero de personas invalido';
    END IF;

    -- Cancelar/finalizar debe seguir siendo posible si el cliente cambio de rol
    -- o la mesa se retiro de servicio despues de crear la reserva.
    IF p_estado IN ('PENDIENTE', 'CONFIRMADA') THEN
        -- Lectura actual y bloqueo compartido tambien del cliente/rol.
        SELECT u.estado, r.nombre INTO v_est_cli, v_rol_cli
          FROM usuarios u JOIN roles r ON r.id_rol = u.id_rol
         WHERE u.id_usuario = p_id_cliente FOR SHARE;
        IF v_rol_cli IS NULL OR v_rol_cli <> 'CLIENTE' THEN
            SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'El usuario no tiene rol CLIENTE (RN-10)';
        END IF;
        IF p_personas > v_cap THEN
            SIGNAL SQLSTATE '45000'
               SET MESSAGE_TEXT = 'La capacidad de la mesa es menor al numero de personas (RN-02)';
        END IF;
        IF v_est_mesa IN ('INACTIVA', 'MANTENIMIENTO') THEN
            SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'La mesa esta fuera de servicio (INACTIVA o MANTENIMIENTO)';
        END IF;
        IF v_est_cli <> 'ACTIVO' THEN
            SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'El cliente esta INACTIVO y no puede reservar';
        END IF;

        IF p_revisar_horario THEN
            SELECT horario_apertura, horario_cierre, anticipacion_minima_minutos
              INTO v_ap, v_ci, v_ant
              FROM configuraciones_restaurante WHERE id_configuracion = 1 FOR SHARE;
            IF v_ap IS NULL THEN
                SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Falta la configuracion del restaurante';
            END IF;

            IF p_hora_inicio < v_ap OR p_hora_fin > v_ci THEN
                SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'La reserva esta fuera del horario del restaurante';
            END IF;
            IF TIMESTAMP(p_fecha, p_hora_inicio) < NOW() + INTERVAL v_ant MINUTE THEN   -- RN-05
                SIGNAL SQLSTATE '45000'
                   SET MESSAGE_TEXT = 'La reserva no respeta la anticipacion minima configurada (RN-05)';
            END IF;

        END IF;

        -- RN-01: cruce con otra reserva activa de la misma mesa.
        -- FOR SHARE = lectura del dato mas reciente (no de una foto anterior).
        -- Se conserva FOR SHARE sobre reservas; el bloqueo exclusivo se toma en mesas.
        SELECT COUNT(*) INTO v_cruces
          FROM reservas
         WHERE id_mesa = p_id_mesa AND fecha = p_fecha
           AND estado IN ('PENDIENTE', 'CONFIRMADA')
           AND (p_id_reserva IS NULL OR id_reserva <> p_id_reserva)
           AND hora_inicio < p_hora_fin AND hora_fin > p_hora_inicio
           FOR SHARE;
        IF v_cruces > 0 THEN
            SIGNAL SQLSTATE '45000'
               SET MESSAGE_TEXT = 'La mesa ya tiene una reserva activa que se cruza en ese horario (RN-01)';
        END IF;
    END IF;
END$$

-- 2.2 Antes de insertar: estado inicial (RN-06), codigo unico (RF-05) y validacion
CREATE TRIGGER trg_reserva_bi BEFORE INSERT ON reservas
FOR EACH ROW
BEGIN
    DECLARE v_n INT;
    DECLARE v_ini VARCHAR(12);

    IF NEW.estado IS NULL THEN
        SELECT estado_inicial_reserva INTO v_ini
          FROM configuraciones_restaurante WHERE id_configuracion = 1;
        IF v_ini IS NULL THEN
            SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Falta la fila de configuraciones_restaurante (RN-06)';
        END IF;
        SET NEW.estado = v_ini;
    END IF;
    IF NEW.estado NOT IN ('PENDIENTE', 'CONFIRMADA') THEN
        SIGNAL SQLSTATE '45000'
           SET MESSAGE_TEXT = 'Una reserva nueva solo puede iniciar PENDIENTE o CONFIRMADA (RN-06)';
    END IF;

    IF NEW.codigo_unico IS NULL OR NEW.codigo_unico = '' THEN
        UPDATE secuencias_reserva SET ultimo = ultimo + 1 WHERE id_secuencia = 1;
        IF ROW_COUNT() <> 1 THEN
            SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Falta la secuencia de reservas';
        END IF;
        SELECT ultimo INTO v_n FROM secuencias_reserva WHERE id_secuencia = 1;
        SET NEW.codigo_unico = CONCAT('RES-', DATE_FORMAT(NOW(), '%Y%m%d'), '-',
                                      LPAD(v_n, GREATEST(5, CHAR_LENGTH(v_n)), '0'));
    END IF;

    CALL sp_validar_reserva(NULL, NEW.id_cliente, NEW.id_mesa, NEW.fecha, NEW.hora_inicio,
                            NEW.hora_fin, NEW.numero_personas, NEW.estado, TRUE);
END$$

-- 2.3 Antes de modificar: codigo inmodificable (RF-05), transiciones (RN-08), revalidacion (RN-09)
CREATE TRIGGER trg_reserva_bu BEFORE UPDATE ON reservas
FOR EACH ROW
BEGIN
    DECLARE v_cambio_datos BOOLEAN;

    IF NOT (NEW.codigo_unico <=> OLD.codigo_unico) THEN
        SIGNAL SQLSTATE '45000'
           SET MESSAGE_TEXT = 'El codigo unico de la reserva no se puede modificar (RF-05)';
    END IF;

    IF NEW.estado <> OLD.estado AND NOT (
           (OLD.estado = 'PENDIENTE'  AND NEW.estado IN ('CONFIRMADA', 'CANCELADA')) OR
           (OLD.estado = 'CONFIRMADA' AND NEW.estado IN ('CANCELADA', 'FINALIZADA'))) THEN
        SIGNAL SQLSTATE '45000'
           SET MESSAGE_TEXT = 'Transicion de estado no permitida; una reserva cancelada no se reactiva (RN-08)';
    END IF;

    IF NEW.estado IS NULL THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'El estado de la reserva no puede ser nulo';
    END IF;

    -- RN-09: se revalida (horario, anticipacion, mesa en servicio, cliente activo y cruces)
    -- si cambia la fecha, el horario, la mesa, el cliente o el numero de personas.
    -- Rol CLIENTE, capacidad y servicio se validan para reservas activas;
    -- cancelar/finalizar sigue permitido cuando el cliente o la mesa cambian.
    SET v_cambio_datos = NOT (NEW.fecha <=> OLD.fecha AND NEW.hora_inicio <=> OLD.hora_inicio
                              AND NEW.hora_fin <=> OLD.hora_fin AND NEW.id_mesa <=> OLD.id_mesa
                              AND NEW.id_cliente <=> OLD.id_cliente
                              AND NEW.numero_personas <=> OLD.numero_personas);

    IF NEW.id_reserva <> OLD.id_reserva THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'El identificador de reserva es inmodificable';
    END IF;
    IF OLD.estado IN ('CANCELADA', 'FINALIZADA') AND v_cambio_datos THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Una reserva terminada no puede reubicarse ni modificarse';
    END IF;

    CALL sp_validar_reserva(OLD.id_reserva, NEW.id_cliente, NEW.id_mesa, NEW.fecha, NEW.hora_inicio,
                            NEW.hora_fin, NEW.numero_personas, NEW.estado, v_cambio_datos);
END$$

-- 2.4 Despues de cambiar una reserva: estado de la mesa (HU-02) y liberacion (RN-07)
CREATE PROCEDURE sp_actualizar_estado_mesa(
    IN p_id_reserva INT, IN p_id_mesa INT, IN p_estado VARCHAR(12), IN p_fecha DATE)
BEGIN
    DECLARE v_confirmadas INT;
    -- Recalcular desde las reservas actuales; FOR SHARE evita una foto antigua
    -- de REPEATABLE READ. Se conservan OCUPADA, INACTIVA y MANTENIMIENTO.
    SELECT COUNT(*) INTO v_confirmadas FROM reservas
     WHERE id_mesa = p_id_mesa AND estado = 'CONFIRMADA' AND fecha = CURRENT_DATE
     FOR SHARE;
    UPDATE mesas SET estado = IF(v_confirmadas > 0, 'RESERVADA', 'LIBRE')
     WHERE id_mesa = p_id_mesa AND estado IN ('LIBRE', 'RESERVADA');
END$$

CREATE TRIGGER trg_reserva_ai AFTER INSERT ON reservas
FOR EACH ROW
BEGIN
    CALL sp_actualizar_estado_mesa(NEW.id_reserva, NEW.id_mesa, NEW.estado, NEW.fecha);
END$$

CREATE TRIGGER trg_reserva_au AFTER UPDATE ON reservas
FOR EACH ROW
BEGIN
    IF OLD.id_mesa <> NEW.id_mesa THEN
        CALL sp_actualizar_estado_mesa(OLD.id_reserva, OLD.id_mesa, OLD.estado, OLD.fecha);
    END IF;
    CALL sp_actualizar_estado_mesa(NEW.id_reserva, NEW.id_mesa, NEW.estado, NEW.fecha);
END$$

-- No reducir capacidad por debajo de una reserva activa aun vigente.
CREATE TRIGGER trg_mesas_capacidad_bu BEFORE UPDATE ON mesas
FOR EACH ROW
BEGIN
    DECLARE v_incompatibles INT;
    IF NEW.capacidad < OLD.capacidad THEN
        SELECT COUNT(*) INTO v_incompatibles FROM reservas
         WHERE id_mesa = OLD.id_mesa AND estado IN ('PENDIENTE', 'CONFIRMADA')
           AND TIMESTAMP(fecha, hora_fin) > NOW() AND numero_personas > NEW.capacidad
         FOR SHARE;
        IF v_incompatibles > 0 THEN
            SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'La capacidad no puede ser menor a la de sus reservas activas';
        END IF;
    END IF;
END$$

-- El estado almacenado de mesa resume las confirmadas de HOY, no un calendario.
-- Ejecutar este procedimiento al abrir el restaurante/cambiar de dia.
CREATE PROCEDURE sp_sincronizar_estados_mesas()
BEGIN
    UPDATE mesas m SET estado = IF(EXISTS (
        SELECT 1 FROM reservas r WHERE r.id_mesa = m.id_mesa
        AND r.fecha = CURRENT_DATE AND r.estado = 'CONFIRMADA'), 'RESERVADA', 'LIBRE')
    WHERE m.estado IN ('LIBRE', 'RESERVADA');
END$$

-- Soft delete: no borrar reservas y perder su historial/estado de mesa.
CREATE TRIGGER trg_reserva_bd BEFORE DELETE ON reservas
FOR EACH ROW
BEGIN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Las reservas se cancelan; no se borran fisicamente';
END$$

-- =====================================================================
-- 3. PROCEDIMIENTO Y VISTAS DE CONSULTA
-- =====================================================================

-- HU-03 / RF-03: mesas disponibles por fecha, horario y numero de personas
--   CALL sp_mesas_disponibles(CURRENT_DATE + INTERVAL 1 DAY, '13:00', '15:00', 2);
CREATE PROCEDURE sp_mesas_disponibles(
    IN p_fecha DATE, IN p_hora_inicio TIME, IN p_hora_fin TIME, IN p_personas INT)
BEGIN
    DECLARE v_ap TIME;
    DECLARE v_ci TIME;
    DECLARE v_ant INT;
    SELECT horario_apertura, horario_cierre, anticipacion_minima_minutos
      INTO v_ap, v_ci, v_ant FROM configuraciones_restaurante WHERE id_configuracion = 1;
    IF v_ap IS NULL OR p_fecha IS NULL OR p_hora_inicio IS NULL OR p_hora_fin IS NULL
       OR p_personas IS NULL OR p_personas <= 0 OR p_hora_fin <= p_hora_inicio
       OR p_hora_inicio < v_ap OR p_hora_fin > v_ci
       OR TIMESTAMP(p_fecha, p_hora_inicio) < NOW() + INTERVAL v_ant MINUTE THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Consulta fuera de horario, anticipacion o parametros invalidos';
    END IF;
    SELECT m.id_mesa, m.numero, m.capacidad, m.ubicacion
      FROM mesas m
     WHERE m.capacidad >= p_personas                                         -- RN-02
       AND m.estado NOT IN ('INACTIVA', 'MANTENIMIENTO')                       -- H-9
       AND NOT EXISTS (
            SELECT 1 FROM reservas r
             WHERE r.id_mesa = m.id_mesa AND r.fecha = p_fecha
               AND r.estado IN ('PENDIENTE', 'CONFIRMADA')
               AND r.hora_inicio < p_hora_fin AND r.hora_fin > p_hora_inicio)
     ORDER BY m.capacidad, m.numero;
END$$

DELIMITER ;

-- HU-05 / RF-07 / RF-08: panel de reservas (filtrar por fecha y estado)
CREATE VIEW v_panel_reservas AS
SELECT r.fecha, r.hora_inicio, r.hora_fin, r.codigo_unico, m.numero AS mesa,
       u.nombre AS cliente, u.telefono, r.numero_personas, r.estado
  FROM reservas r
  JOIN mesas    m ON m.id_mesa    = r.id_mesa
  JOIN usuarios u ON u.id_usuario = r.id_cliente;

-- HU-11 / RF-18: historial de reservas por cliente (filtrar por id_cliente)
CREATE VIEW v_historial_cliente AS
SELECT r.id_cliente, r.codigo_unico, r.fecha, r.hora_inicio, m.numero AS mesa,
       r.numero_personas, r.estado
  FROM reservas r
  JOIN mesas m ON m.id_mesa = r.id_mesa;

-- Vistas del portal del cliente (RN-10). SQL SECURITY DEFINER: el usuario de BD del backend solo
-- necesita SELECT sobre estas vistas, no sobre las tablas. Exponen id_cliente para que el backend
-- SIEMPRE filtre con WHERE id_cliente = <id tomado de la sesion/token, nunca del request>.
-- No incluyen correo, telefono ni hash. Las vistas NO aislan filas por si solas:
-- SELECT sin WHERE muestra reservas de todos los clientes. Solo el backend confiable
-- usa esta cuenta compartida; nunca dar sus credenciales al cliente final.
-- Usar consultas preparadas: WHERE id_cliente = ?, enlazado a la sesion autenticada.
-- v_panel_reservas y v_historial_cliente son de recepcion/administracion: no se otorgan al portal.
-- v_reservas_activas_cliente: solo reservas vigentes (PENDIENTE o CONFIRMADA, desde hoy).
CREATE OR REPLACE ALGORITHM = MERGE SQL SECURITY DEFINER VIEW v_reservas_activas_cliente AS
SELECT r.id_cliente, r.id_reserva, r.codigo_unico, r.fecha, r.hora_inicio,
       r.hora_fin, r.numero_personas, r.estado,
       m.numero AS numero_mesa, m.ubicacion
  FROM reservas r
  JOIN mesas m ON m.id_mesa = r.id_mesa
 WHERE r.estado IN ('PENDIENTE', 'CONFIRMADA')
   AND r.fecha >= CURRENT_DATE;

-- v_catalogo_mesas_publico: solo mesas en servicio, sin datos administrativos internos.
CREATE OR REPLACE ALGORITHM = MERGE SQL SECURITY DEFINER VIEW v_catalogo_mesas_publico AS
SELECT id_mesa, numero, capacidad, ubicacion
  FROM mesas
 WHERE estado IN ('LIBRE', 'RESERVADA', 'OCUPADA');

-- v_notificaciones_cliente: mensajes del cliente y codigo de reserva para el QR
-- (el QR se genera en la aplicacion a partir de codigo_unico; no se almacena).
CREATE OR REPLACE ALGORITHM = MERGE SQL SECURITY DEFINER VIEW v_notificaciones_cliente AS
SELECT r.id_cliente, n.id_notificacion, r.codigo_unico AS codigo_qr,
       r.fecha, r.hora_inicio, n.tipo, n.mensaje, n.fecha_envio, n.estado_envio
  FROM notificaciones n
  JOIN reservas r ON r.id_reserva = n.id_reserva;

-- =====================================================================
-- 4. DATOS DE PRUEBA (ficticios)
-- =====================================================================

INSERT INTO roles (nombre) VALUES ('CLIENTE'), ('RECEPCIONISTA'), ('ADMINISTRADOR');

INSERT INTO permisos (nombre, descripcion) VALUES
 ('CONSULTAR_DISPONIBILIDAD', 'Consultar mesas disponibles'),
 ('GESTIONAR_RESERVAS_PROPIAS', 'Crear, modificar, cancelar y ver reservas propias'),
 ('EDITAR_PERFIL_PROPIO', 'Actualizar los datos del propio perfil'),
 ('GESTIONAR_MESAS', 'Registrar y editar mesas'),
 ('VER_PANEL_RESERVAS', 'Ver el panel de reservas del dia'),
 ('GESTIONAR_RESERVAS_TODAS', 'Confirmar y reubicar cualquier reserva'),
 ('BUSCAR_CLIENTES', 'Buscar clientes por nombre, telefono o correo'),
 ('GESTIONAR_USUARIOS_ROLES', 'Administrar usuarios, roles y permisos'),
 ('CONFIGURAR_RESTAURANTE', 'Configurar parametros generales');

INSERT INTO roles_permisos (id_rol, id_permiso)
SELECT r.id_rol, p.id_permiso FROM roles r JOIN permisos p ON
   (r.nombre = 'CLIENTE' AND p.nombre IN
        ('CONSULTAR_DISPONIBILIDAD', 'GESTIONAR_RESERVAS_PROPIAS', 'EDITAR_PERFIL_PROPIO'))
OR (r.nombre = 'RECEPCIONISTA' AND p.nombre IN
        ('CONSULTAR_DISPONIBILIDAD', 'GESTIONAR_MESAS', 'VER_PANEL_RESERVAS',
         'GESTIONAR_RESERVAS_TODAS', 'BUSCAR_CLIENTES'))
OR (r.nombre = 'ADMINISTRADOR');          -- el administrador recibe todos los permisos

INSERT INTO configuraciones_restaurante (id_configuracion) VALUES (1);   -- valores por defecto
INSERT INTO secuencias_reserva (id_secuencia, ultimo) VALUES (1, 0);

-- Ids de rol para asignar a cada usuario (un unico rol por usuario, usuarios.id_rol)
SELECT id_rol INTO @r_cli FROM roles WHERE nombre = 'CLIENTE';
SELECT id_rol INTO @r_rec FROM roles WHERE nombre = 'RECEPCIONISTA';
SELECT id_rol INTO @r_adm FROM roles WHERE nombre = 'ADMINISTRADOR';

-- Los hashes son marcadores ficticios; la aplicacion debe generar hashes reales (bcrypt/argon2)
INSERT INTO usuarios (nombre, correo, telefono, contrasena_hash, id_rol) VALUES
 ('Laura Admin',        'admin@restaurante.test',      '3001000001', '$2b$10$HASH_FICTICIO_ADMIN', @r_adm),
 ('Camilo Recepcion',   'recepcion@restaurante.test',  '3001000002', '$2b$10$HASH_FICTICIO_RECEP', @r_rec),
 ('Ana Torres',         'ana.torres@correo.test',      '3102000001', '$2b$10$HASH_FICTICIO_C1',    @r_cli),
 ('Carlos Rojas',       'carlos.rojas@correo.test',    '3102000002', '$2b$10$HASH_FICTICIO_C2',    @r_cli),
 ('Marta Perdomo',      'marta.perdomo@correo.test',   '3102000003', '$2b$10$HASH_FICTICIO_C3',    @r_cli),
 ('Julian Cabrera',     'julian.cabrera@correo.test',  '3102000004', '$2b$10$HASH_FICTICIO_C4',    @r_cli),
 ('Sofia Ramirez',      'sofia.ramirez@correo.test',   '3102000005', '$2b$10$HASH_FICTICIO_C5',    @r_cli),
 ('Pedro Gomez',        'pedro.gomez@correo.test',     '3102000006', '$2b$10$HASH_FICTICIO_C6',    @r_cli);

INSERT INTO mesas (numero, capacidad, ubicacion, estado) VALUES
 (1, 2, 'Ventana', 'LIBRE'), (2, 2, 'Ventana', 'LIBRE'), (3, 4, 'Salon principal', 'LIBRE'),
 (4, 4, 'Salon principal', 'LIBRE'), (5, 4, 'Terraza', 'LIBRE'), (6, 6, 'Terraza', 'LIBRE'),
 (7, 8, 'Salon privado', 'MANTENIMIENTO'),      -- fuera de servicio (H-9): no se ofrece ni recibe reservas
 (8, 10, 'Salon privado', 'LIBRE');

-- Ids que se reutilizan abajo. Nota de MySQL: un INSERT/UPDATE de reserva NO puede
-- consultar la tabla mesas en una subconsulta, porque sus triggers modifican mesa
-- (error 1442). Por eso aqui se guardan los ids en variables y se usan directamente.
SELECT id_mesa INTO @m1 FROM mesas WHERE numero = 1;
SELECT id_mesa INTO @m2 FROM mesas WHERE numero = 2;
SELECT id_mesa INTO @m3 FROM mesas WHERE numero = 3;
SELECT id_mesa INTO @m4 FROM mesas WHERE numero = 4;
SELECT id_mesa INTO @m5 FROM mesas WHERE numero = 5;
SELECT id_mesa INTO @m6 FROM mesas WHERE numero = 6;
SELECT id_mesa INTO @m8 FROM mesas WHERE numero = 8;
SELECT id_usuario INTO @u_ana    FROM usuarios WHERE correo = 'ana.torres@correo.test';
SELECT id_usuario INTO @u_carlos FROM usuarios WHERE correo = 'carlos.rojas@correo.test';
SELECT id_usuario INTO @u_marta  FROM usuarios WHERE correo = 'marta.perdomo@correo.test';
SELECT id_usuario INTO @u_julian FROM usuarios WHERE correo = 'julian.cabrera@correo.test';
SELECT id_usuario INTO @u_sofia  FROM usuarios WHERE correo = 'sofia.ramirez@correo.test';

-- Reservas: fechas relativas a hoy para respetar la anticipacion minima (RN-05).
-- No se indica codigo_unico: lo genera el trigger (RF-05).
INSERT INTO reservas (id_cliente, id_mesa, fecha, hora_inicio, hora_fin, numero_personas, estado) VALUES
 (@u_ana,    @m3, CURRENT_DATE + INTERVAL 1 DAY, '13:00:00', '15:00:00', 4, 'CONFIRMADA'),
 (@u_carlos, @m1, CURRENT_DATE + INTERVAL 1 DAY, '13:00:00', '14:30:00', 2, 'PENDIENTE'),
 (@u_marta,  @m6, CURRENT_DATE + INTERVAL 1 DAY, '19:00:00', '21:00:00', 6, 'CONFIRMADA'),
 (@u_julian, @m3, CURRENT_DATE + INTERVAL 1 DAY, '15:00:00', '17:00:00', 3, 'PENDIENTE'),   -- contigua a la 1ra (permitido)
 (@u_sofia,  @m8, CURRENT_DATE + INTERVAL 2 DAY, '20:00:00', '22:00:00', 9, 'CONFIRMADA'),
 (@u_ana,    @m5, CURRENT_DATE + INTERVAL 3 DAY, '12:00:00', '13:30:00', 4, 'PENDIENTE'),
 (@u_carlos, @m2, CURRENT_DATE + INTERVAL 3 DAY, '19:00:00', '20:30:00', 2, 'CONFIRMADA'),
 (@u_marta,  @m4, CURRENT_DATE + INTERVAL 4 DAY, '18:00:00', '20:00:00', 4, 'CONFIRMADA');

-- Una cancelada (libera la mesa; la misma mesa/horario puede reservarse de nuevo, RN-07)
UPDATE reservas SET estado = 'CANCELADA'
 WHERE id_cliente = @u_carlos AND id_mesa = @m1;
INSERT INTO reservas (id_cliente, id_mesa, fecha, hora_inicio, hora_fin, numero_personas, estado)
VALUES (@u_julian, @m1, CURRENT_DATE + INTERVAL 1 DAY, '13:00:00', '14:00:00', 2, 'CONFIRMADA');

-- Una finalizada (ejemplo del ciclo de vida completo)
UPDATE reservas SET estado = 'FINALIZADA' WHERE id_mesa = @m4;

-- Notificaciones de las reservas confirmadas o finalizadas
INSERT INTO notificaciones (id_reserva, tipo, mensaje, fecha_envio, estado_envio)
SELECT id_reserva, 'CONFIRMACION',
       CONCAT('Su reserva ', codigo_unico, ' fue registrada correctamente.'), NOW(), 'ENVIADA'
  FROM reservas WHERE estado IN ('CONFIRMADA', 'FINALIZADA');

-- =====================================================================
-- 4.1 AUDITORIA RN-12 (instalada despues de los datos iniciales de arranque)
-- Todas las operaciones posteriores requieren un responsable ACTIVO existente.
-- El backend establece @usuario_actual desde su sesion autenticada en cada
-- transaccion y lo limpia al devolver la conexion al pool. No es autenticacion SQL.
-- Conceder escritura solo al backend administrativo confiable.
-- =====================================================================
DELIMITER $$
CREATE PROCEDURE sp_registrar_cambio(IN p_afectado INT, IN p_descripcion VARCHAR(300))
BEGIN
    DECLARE v_responsable INT DEFAULT NULL;
    SELECT id_usuario INTO v_responsable FROM usuarios
     WHERE id_usuario = @usuario_actual AND estado = 'ACTIVO' FOR SHARE;
    IF v_responsable IS NULL THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'RN-12: defina @usuario_actual con un responsable activo';
    END IF;
    INSERT INTO registros_cambio (id_usuario_responsable, id_usuario_afectado, descripcion)
    VALUES (v_responsable, p_afectado, p_descripcion);
END$$

CREATE TRIGGER trg_usuarios_rol_au AFTER UPDATE ON usuarios
FOR EACH ROW
BEGIN
    IF NOT (NEW.id_rol <=> OLD.id_rol) THEN
        CALL sp_registrar_cambio(NEW.id_usuario,
             CONCAT('Rol cambiado, id_rol ', OLD.id_rol, ' a ', NEW.id_rol));
    END IF;
END$$

CREATE TRIGGER trg_roles_ai AFTER INSERT ON roles
FOR EACH ROW
BEGIN
    CALL sp_registrar_cambio(NULL, CONCAT('Rol creado: ', NEW.id_rol, ' ', NEW.nombre));
END$$

CREATE TRIGGER trg_roles_au AFTER UPDATE ON roles
FOR EACH ROW
BEGIN
    IF NEW.id_rol <> OLD.id_rol THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'El identificador de rol es inmodificable';
    END IF;
    CALL sp_registrar_cambio(NULL, CONCAT('Rol modificado: ', NEW.id_rol, ' ', OLD.nombre, ' -> ', NEW.nombre));
END$$

CREATE TRIGGER trg_roles_bd BEFORE DELETE ON roles
FOR EACH ROW
BEGIN
    CALL sp_registrar_cambio(NULL, CONCAT('Rol eliminado: ', OLD.id_rol, ' ', OLD.nombre));
END$$

CREATE TRIGGER trg_permisos_ai AFTER INSERT ON permisos
FOR EACH ROW
BEGIN
    CALL sp_registrar_cambio(NULL, CONCAT('Permiso creado: ', NEW.id_permiso, ' ', NEW.nombre));
END$$

CREATE TRIGGER trg_permisos_au AFTER UPDATE ON permisos
FOR EACH ROW
BEGIN
    IF NEW.id_permiso <> OLD.id_permiso THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'El identificador de permiso es inmodificable';
    END IF;
    CALL sp_registrar_cambio(NULL, CONCAT('Permiso modificado: ', NEW.id_permiso, ' ', OLD.nombre, ' -> ', NEW.nombre,
             '; descripcion: ', LEFT(COALESCE(OLD.descripcion, '(NULL)'), 40),
             ' -> ', LEFT(COALESCE(NEW.descripcion, '(NULL)'), 40)));
END$$

CREATE TRIGGER trg_permisos_bd BEFORE DELETE ON permisos
FOR EACH ROW
BEGIN
    CALL sp_registrar_cambio(NULL, CONCAT('Permiso eliminado: ', OLD.id_permiso, ' ', OLD.nombre));
END$$

CREATE TRIGGER trg_roles_permisos_ai AFTER INSERT ON roles_permisos
FOR EACH ROW
BEGIN
    CALL sp_registrar_cambio(NULL, CONCAT('Permiso asignado: rol ', NEW.id_rol, ', permiso ', NEW.id_permiso));
END$$

CREATE TRIGGER trg_roles_permisos_au AFTER UPDATE ON roles_permisos
FOR EACH ROW
BEGIN
    CALL sp_registrar_cambio(NULL, CONCAT('Asignacion modificada: rol/permiso ', OLD.id_rol, '/', OLD.id_permiso, ' -> ', NEW.id_rol, '/', NEW.id_permiso));
END$$

CREATE TRIGGER trg_roles_permisos_ad AFTER DELETE ON roles_permisos
FOR EACH ROW
BEGIN
    CALL sp_registrar_cambio(NULL, CONCAT('Permiso revocado: rol ', OLD.id_rol, ', permiso ', OLD.id_permiso));
END$$

DELIMITER ;

-- Auditoria de ejemplo (RN-12): el administrador cambia el rol de un usuario (un solo rol por usuario)
SET @usuario_actual = (SELECT id_usuario FROM usuarios WHERE correo = 'admin@restaurante.test');
UPDATE usuarios SET id_rol = @r_rec WHERE correo = 'pedro.gomez@correo.test';
SET @usuario_actual = NULL;

-- Soft delete de ejemplo (HU-11, RN-08): se inactiva a un usuario sin borrarlo
-- UPDATE usuarios SET estado = 'INACTIVO' WHERE correo = 'sofia.ramirez@correo.test';

-- =====================================================================
-- 5. CONSULTAS DE VERIFICACION (ejecutar despues de cargar)
-- =====================================================================
-- Mesas libres manana de 13:00 a 15:00 para 2 personas:
--   CALL sp_mesas_disponibles(CURRENT_DATE + INTERVAL 1 DAY, '13:00', '15:00', 2);
-- Panel de reservas de manana, solo confirmadas:
--   SELECT * FROM v_panel_reservas WHERE fecha = CURRENT_DATE + INTERVAL 1 DAY AND estado = 'CONFIRMADA' ORDER BY hora_inicio;
-- Historial de un cliente:
--   SELECT * FROM v_historial_cliente WHERE id_cliente = 3 ORDER BY fecha DESC;
-- Portal del cliente:
--   SELECT * FROM v_reservas_activas_cliente WHERE id_cliente = 3;
--   SELECT * FROM v_catalogo_mesas_publico;            -- no incluye la mesa 7 (MANTENIMIENTO)
--   SELECT * FROM v_notificaciones_cliente WHERE id_cliente = 3;
-- Auditoria del cambio de rol:
--   SELECT * FROM registros_cambio;
-- Permisos sugeridos para el backend (ejecutar con un administrador de MySQL; ajustar usuario y clave):
--   CREATE USER 'portal_cliente'@'localhost' IDENTIFIED BY '<clave>';
--   GRANT SELECT ON reservas_restaurante.v_reservas_activas_cliente TO 'portal_cliente'@'localhost';
--   GRANT SELECT ON reservas_restaurante.v_catalogo_mesas_publico   TO 'portal_cliente'@'localhost';
--   GRANT SELECT ON reservas_restaurante.v_notificaciones_cliente   TO 'portal_cliente'@'localhost';
-- Estado inicial segun la configuracion (RN-06): sin indicar estado, toma estado_inicial_reserva:
--   UPDATE configuraciones_restaurante SET estado_inicial_reserva = 'CONFIRMADA' WHERE id_configuracion = 1;
--   INSERT INTO reservas (id_cliente,id_mesa,fecha,hora_inicio,hora_fin,numero_personas)
--   VALUES (3,5,CURRENT_DATE + INTERVAL 6 DAY,'13:00','14:00',2);   -- queda CONFIRMADA
-- Debe FALLAR (cambiar numero_personas por encima de la capacidad, RN-02):
--   UPDATE reservas SET numero_personas = 20 WHERE id_reserva = 1;
-- Debe FALLAR (cruce en mesa 3, RN-01):
--   INSERT INTO reservas (id_cliente,id_mesa,fecha,hora_inicio,hora_fin,numero_personas,estado)
--   VALUES (3,3,CURRENT_DATE + INTERVAL 1 DAY,'14:00','16:00',4,'CONFIRMADA');
-- Debe FALLAR (capacidad insuficiente, RN-02):
--   INSERT INTO reservas (id_cliente,id_mesa,fecha,hora_inicio,hora_fin,numero_personas,estado)
--   VALUES (3,1,CURRENT_DATE + INTERVAL 5 DAY,'13:00','14:00',5,'PENDIENTE');
-- Debe FALLAR (reactivar cancelada, RN-08):
--   UPDATE reservas SET estado='CONFIRMADA' WHERE estado='CANCELADA';
-- Debe FALLAR (mesa en MANTENIMIENTO, H-9):
--   INSERT INTO reservas (id_cliente,id_mesa,fecha,hora_inicio,hora_fin,numero_personas,estado)
--   VALUES (3,7,CURRENT_DATE + INTERVAL 5 DAY,'13:00','14:00',4,'PENDIENTE');

-- Extensión aditiva para RF-20. Aplicar con usuario instalador, no con la cuenta web.
USE reservas_restaurante;
CREATE TABLE IF NOT EXISTS migraciones_aplicadas (
  version VARCHAR(80) PRIMARY KEY,
  aplicada DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB;
CREATE TABLE IF NOT EXISTS limites_recuperacion (
  clave BINARY(32) PRIMARY KEY,
  ultimo DATETIME NULL
) ENGINE=InnoDB;
CREATE TABLE IF NOT EXISTS recuperaciones_acceso (
  id CHAR(36) PRIMARY KEY,
  id_usuario INT NULL,
  correo_hmac BINARY(32) NOT NULL,
  origen_hmac BINARY(32) NOT NULL,
  codigo_hmac BINARY(32) NOT NULL,
  concesion_hmac BINARY(32) NULL,
  creado DATETIME NOT NULL,
  valido_hasta DATETIME NOT NULL,
  intentos SMALLINT UNSIGNED NOT NULL DEFAULT 0,
  verificado BOOLEAN NOT NULL DEFAULT FALSE,
  usado BOOLEAN NOT NULL DEFAULT FALSE,
  estado_envio VARCHAR(20) NOT NULL DEFAULT 'PENDIENTE',
  CONSTRAINT fk_recuperacion_usuario FOREIGN KEY(id_usuario) REFERENCES usuarios(id_usuario) ON DELETE RESTRICT,
  CONSTRAINT ck_recuperacion_expiracion CHECK (valido_hasta > creado),
  INDEX ix_recuperacion_correo(correo_hmac,creado),
  INDEX ix_recuperacion_origen(origen_hmac,creado)
) ENGINE=InnoDB;
GRANT INSERT, UPDATE ON reservas_restaurante.recuperaciones_acceso TO 'la_mesa_app'@'%';
GRANT INSERT, UPDATE ON reservas_restaurante.limites_recuperacion TO 'la_mesa_app'@'%';
INSERT INTO migraciones_aplicadas(version) VALUES ('V001__recuperacion_acceso') ON DUPLICATE KEY UPDATE version=VALUES(version);

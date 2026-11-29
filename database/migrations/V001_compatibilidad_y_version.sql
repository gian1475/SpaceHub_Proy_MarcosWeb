-- Ejecutar sobre una base SpaceHub existente, antes de iniciar esta version.
USE spacehub_db;

CREATE TABLE IF NOT EXISTS schema_migrations (
  version VARCHAR(50) PRIMARY KEY,
  aplicada_en TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

SET
  @ddl = IF(
    EXISTS (
      SELECT
        1
      FROM
        information_schema.columns
      WHERE
        table_schema = DATABASE()
        AND table_name = 'usuarios'
        AND column_name = 'activo'
    ),
    'SELECT 1',
    'ALTER TABLE usuarios ADD COLUMN activo BIT NOT NULL DEFAULT 1'
  );

PREPARE migracion
FROM
  @ddl;

EXECUTE migracion;

DEALLOCATE PREPARE migracion;

SET
  @ddl = IF(
    EXISTS (
      SELECT
        1
      FROM
        information_schema.columns
      WHERE
        table_schema = DATABASE()
        AND table_name = 'usuarios'
        AND column_name = 'version_token'
    ),
    'SELECT 1',
    'ALTER TABLE usuarios ADD COLUMN version_token BIGINT NOT NULL DEFAULT 0'
  );

PREPARE migracion
FROM
  @ddl;

EXECUTE migracion;

DEALLOCATE PREPARE migracion;

SET
  @ddl = IF(
    EXISTS (
      SELECT
        1
      FROM
        information_schema.columns
      WHERE
        table_schema = DATABASE()
        AND table_name = 'servicios'
        AND column_name = 'propietario_id'
    ),
    'SELECT 1',
    'ALTER TABLE servicios ADD COLUMN propietario_id BIGINT NULL'
  );

PREPARE migracion
FROM
  @ddl;

EXECUTE migracion;

DEALLOCATE PREPARE migracion;

SET
  @ddl = IF(
    EXISTS (
      SELECT
        1
      FROM
        information_schema.columns
      WHERE
        table_schema = DATABASE()
        AND table_name = 'servicios'
        AND column_name = 'version'
    ),
    'SELECT 1',
    'ALTER TABLE servicios ADD COLUMN version BIGINT NOT NULL DEFAULT 0'
  );

PREPARE migracion
FROM
  @ddl;

EXECUTE migracion;

DEALLOCATE PREPARE migracion;

CREATE TABLE IF NOT EXISTS mensajes_contacto (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  nombre VARCHAR(100) NOT NULL,
  correo VARCHAR(100) NOT NULL,
  motivo VARCHAR(20) NOT NULL,
  mensaje VARCHAR(2000) NOT NULL,
  fecha DATETIME(6) NOT NULL,
  atendido BIT NOT NULL DEFAULT 0
) ENGINE = InnoDB;

SET
  @ddl = IF(
    EXISTS (
      SELECT
        1
      FROM
        information_schema.key_column_usage
      WHERE
        table_schema = DATABASE()
        AND table_name = 'servicios'
        AND column_name = 'propietario_id'
        AND referenced_table_name = 'usuarios'
    ),
    'SELECT 1',
    'ALTER TABLE servicios ADD CONSTRAINT fk_servicios_propietario FOREIGN KEY (propietario_id) REFERENCES usuarios(id) ON DELETE RESTRICT ON UPDATE RESTRICT'
  );

PREPARE migracion
FROM
  @ddl;

EXECUTE migracion;

DEALLOCATE PREPARE migracion;

INSERT IGNORE INTO
  schema_migrations (version)
VALUES
  ('V001_compatibilidad_y_version');

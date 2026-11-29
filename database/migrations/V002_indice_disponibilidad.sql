-- Compatible con bases existentes; no modifica ni elimina reservas.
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
        information_schema.statistics
      WHERE
        table_schema = DATABASE()
        AND table_name = 'reservas'
        AND index_name = 'idx_reserva_disponibilidad'
    ),
    'SELECT 1',
    'CREATE INDEX idx_reserva_disponibilidad ON reservas (servicio_id, fecha, estado, hora_inicio, hora_fin)'
  );

PREPARE migracion
FROM
  @ddl;

EXECUTE migracion;

DEALLOCATE PREPARE migracion;

INSERT IGNORE INTO
  schema_migrations (version)
VALUES
  ('V002_indice_disponibilidad');

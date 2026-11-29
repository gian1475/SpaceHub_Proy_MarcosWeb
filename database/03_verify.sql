-- Revisamos las tablas, sus registros y las relaciones después de importar los datos.
USE spacehub_db;

SHOW TABLES;

SELECT
  'roles' AS tabla,
  COUNT(*) AS cantidad
FROM
  roles
UNION ALL
SELECT
  'usuarios',
  COUNT(*)
FROM
  usuarios
UNION ALL
SELECT
  'categorias',
  COUNT(*)
FROM
  categorias
UNION ALL
SELECT
  'servicios',
  COUNT(*)
FROM
  servicios
UNION ALL
SELECT
  'servicio_incluidos',
  COUNT(*)
FROM
  servicio_incluidos
UNION ALL
SELECT
  'servicio_imagenes',
  COUNT(*)
FROM
  servicio_imagenes
UNION ALL
SELECT
  'reservas',
  COUNT(*)
FROM
  reservas
UNION ALL
SELECT
  'mensajes_contacto',
  COUNT(*)
FROM
  mensajes_contacto;

SELECT
  u.id,
  u.nombres,
  u.apellidos,
  u.correo,
  r.nombre AS rol,
  u.activo
FROM
  usuarios u
  JOIN roles r ON r.id = u.rol_id
ORDER BY
  u.id;

SELECT
  r.id,
  u.correo,
  s.nombre,
  c.nombre AS categoria,
  r.fecha,
  r.hora_inicio,
  r.hora_fin,
  r.total,
  r.estado
FROM
  reservas r
  JOIN usuarios u ON u.id = r.usuario_id
  JOIN servicios s ON s.id = r.servicio_id
  JOIN categorias c ON c.id = s.categoria_id
ORDER BY
  r.id;

SELECT
  TABLE_NAME,
  COLUMN_NAME,
  REFERENCED_TABLE_NAME,
  REFERENCED_COLUMN_NAME
FROM
  information_schema.KEY_COLUMN_USAGE
WHERE
  TABLE_SCHEMA = 'spacehub_db'
  AND REFERENCED_TABLE_NAME IS NOT NULL
ORDER BY
  TABLE_NAME,
  COLUMN_NAME;

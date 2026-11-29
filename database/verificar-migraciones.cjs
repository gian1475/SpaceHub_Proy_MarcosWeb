// Prueba con MySQL real. Usa bases temporales y nunca importa datos personales.
// SPACEHUB_TEST_MYSQL_BIN debe apuntar al cliente mysql; el servidor debe estar iniciado.
const { spawnSync } = require("node:child_process");
const fs = require("node:fs");
const path = require("node:path");
const assert = require("node:assert/strict");
const cliente = process.env.SPACEHUB_TEST_MYSQL_BIN;
if (!cliente)
  throw new Error("Configura SPACEHUB_TEST_MYSQL_BIN para ejecutar esta prueba opcional.");
const argumentos = [
  "--protocol=TCP",
  "-h",
  "127.0.0.1",
  "-P",
  process.env.SPACEHUB_TEST_MYSQL_PORT || "3306",
  "-u",
  process.env.SPACEHUB_TEST_MYSQL_USER || "root",
  "--default-character-set=utf8mb4",
  "--batch",
  "--skip-column-names",
];
function ejecutar(sql) {
  const resultado = spawnSync(cliente, argumentos, {
    input: sql,
    encoding: "utf8",
    windowsHide: true,
  });
  if (resultado.error) throw resultado.error;
  if (resultado.status !== 0) throw new Error(resultado.stderr);
  return resultado.stdout.trim();
}
const esquema = fs.readFileSync(path.join(__dirname, "01_schema.sql"), "utf8");
const migracion = fs.readFileSync(
  path.join(__dirname, "migrations/V001_compatibilidad_y_version.sql"),
  "utf8",
);
const indice = fs.readFileSync(
  path.join(__dirname, "migrations/V002_indice_disponibilidad.sql"),
  "utf8",
);
for (const antigua of [false, true]) {
  const base = `spacehub_test_${Date.now()}_${antigua ? "antigua" : "nueva"}`;
  assert.match(base, /^spacehub_test_\d+_(antigua|nueva)$/);
  const adaptar = (sql) => sql.replaceAll("spacehub_db", base);
  try {
    let inicial = adaptar(esquema);
    if (antigua) {
      inicial = inicial
        .replace(/^  (?:version|activo|version_token|propietario_id) .+\r?\n/gm, "")
        .replace(/,\r?\n  CONSTRAINT fk_servicios_propietario[^\n]+/, "")
        .replace(
          /CREATE TABLE IF NOT EXISTS mensajes_contacto \([\s\S]*?\) ENGINE\s*=\s*InnoDB;/,
          "",
        );
    }
    ejecutar(inicial);
    ejecutar(`USE ${base};
      INSERT INTO roles(nombre) VALUES ('CLIENTE');
      INSERT INTO usuarios(nombres,apellidos,correo,password,rol_id) VALUES ('Prueba','Migracion','migracion@example.com','hash-de-prueba',1);
      INSERT INTO categorias(nombre) VALUES ('Prueba');
      INSERT INTO servicios(nombre,categoria_id,distrito,direccion,precio_por_hora,capacidad,estado) VALUES ('Se conserva',1,'Lima','Prueba',25.50,10,'Disponible');`);
    ejecutar(adaptar(migracion));
    ejecutar(adaptar(migracion));
    ejecutar(
      `USE ${base}; CREATE INDEX idx_test_servicio ON reservas(servicio_id); DROP INDEX idx_reserva_disponibilidad ON reservas;`,
    );
    ejecutar(adaptar(indice));
    ejecutar(adaptar(indice));
    assert.equal(
      ejecutar(
        `SELECT GROUP_CONCAT(column_name ORDER BY seq_in_index) FROM information_schema.statistics WHERE table_schema='${base}' AND table_name='reservas' AND index_name='idx_reserva_disponibilidad';`,
      ),
      "servicio_id,fecha,estado,hora_inicio,hora_fin",
    );
    assert.equal(
      ejecutar(`USE ${base}; SELECT CONCAT(nombre, ':', version) FROM servicios;`),
      "Se conserva:0",
    );
    assert.equal(ejecutar(`USE ${base}; SELECT COUNT(*) FROM schema_migrations;`), "2");
    assert.equal(
      ejecutar(`USE ${base}; SELECT CONCAT(activo + 0, ':', version_token) FROM usuarios;`),
      "1:0",
    );
    assert.throws(
      () => ejecutar(`USE ${base}; UPDATE servicios SET propietario_id=999;`),
      /foreign key/i,
    );
    assert.throws(
      () => ejecutar(`USE ${base}; UPDATE servicios SET precio_por_hora=0;`),
      /check constraint/i,
    );
    console.log(
      `OK: ${antigua ? "actualizacion" : "instalacion nueva"}, repeticion sin perdida de datos y restricciones.`,
    );
  } finally {
    ejecutar(`DROP DATABASE IF EXISTS ${base};`);
  }
}

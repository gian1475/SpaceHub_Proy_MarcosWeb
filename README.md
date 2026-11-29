# SpaceHub

Aplicación académica para consultar espacios y gestionar reservas con Spring Boot, Thymeleaf y MySQL.

## Ejecutar

Si ya tienes una base de una entrega anterior, ejecuta primero
[`database/migrations/V001_compatibilidad_y_version.sql`](database/migrations/V001_compatibilidad_y_version.sql)
en MySQL Workbench. El arranque ahora solo valida el esquema; no modifica tablas.
La instalación nueva sigue usando `database/01_schema.sql` y `database/02_seed.sql`.

Abre esta carpeta, la que contiene `pom.xml`, en VS Code. Con MySQL encendido y los datos importados, ejecuta:

```powershell
.\iniciar-spacehub.ps1
```

Introduce las credenciales de MySQL y abre [SpaceHub](http://localhost:8080) cuando termine el arranque. Mantén la terminal abierta.

La [guía de instalación y demostración](database/README.md) explica la carga inicial, las cuentas de ejemplo, los CRUD, el DTO y las consultas en cascada.

## Verificar

Para mantener el formato del código, ejecuta `npm ci` y luego `npm run format`.
Comprueba el estilo con `npm run format:check` y las pruebas JavaScript con `npm test`.

```powershell
.\mvnw.cmd verify
node --test src/test/js/interfaz.test.cjs cliente-api/server.test.cjs cliente-api/interfaz.test.cjs
```

Las pruebas Java usan H2 en memoria y no modifican MySQL. Las pruebas JavaScript requieren Node.js 18 o superior. Los archivos de compilación se generan en `target/`.

La prueba opcional con MySQL real y el registro de mejoras se explican en
[`database/README.md`](database/README.md) y [`docs/MEJORAS_AVANCE_ROD_2.md`](docs/MEJORAS_AVANCE_ROD_2.md).

## Alcance

ADMIN puede gestionar roles y cuentas activas desde `/admin/usuarios`. La API requiere JWT: `POST /api/auth/login` recibe correo y contraseña y entrega un token para enviar como `Authorization: Bearer ...`. Incluye `GET /api/servicios` y `GET`/`POST /api/reservas`; el listado de reservas pertenece al usuario autenticado. El cliente Node solicita credenciales y usa ese mismo contrato. Consulta los ejemplos y configuración de la clave en [database/README.md](database/README.md).

La página **Consulta API** está disponible en `/consulta-api`. Para demostrar consumo fuera de Spring Boot, ejecuta `node cliente-api/server.cjs` en otra terminal y abre la dirección que indique la terminal con Spring iniciado. La API protegida con JWT empieza en `/api/v1/categorias` y `/api/v1/espacios`.

Incluye catálogo, registro, sesiones, permisos administrativos, CRUD de categorías, espacios y reservas, listados con DTO y filtros Categoría → Espacio en dos páginas. Incluye bandeja de mensajes de contacto para administradores y gestión de espacios y solicitudes para propietarios. Los pagos y el envío de correos no están implementados.

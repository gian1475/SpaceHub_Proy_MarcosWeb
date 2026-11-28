http://localhost:8080

# SpaceHub Guía de instalación y ejecución

## Actualización de Avance-Rod-2

Para una base existente, haz una copia de respaldo y ejecuta
`database/migrations/V001_compatibilidad_y_version.sql` antes de arrancar esta rama.
El script agrega las columnas de compatibilidad y `servicios.version`, comprueba
la relación de propietario y registra la migración. Se puede repetir si una
ejecución se interrumpe. No edites una migración aplicada: agrega otra versión.
Hibernate mantiene `ddl-auto=validate`; el código Java ya no ejecuta DDL.

Para instalar desde cero, usa `01_schema.sql` y después `02_seed.sql`, como antes.
La migración es compatible también con esa instalación.

### Prueba opcional con MySQL real

Requiere un servidor de pruebas y un usuario con permiso para crear y eliminar
bases. El script crea nombres `spacehub_test_*`, comprueba instalación nueva y
actualización con datos, aplica la migración dos veces y elimina únicamente las
bases temporales creadas por esa ejecución.

```powershell
$env:SPACEHUB_TEST_MYSQL_BIN = 'C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe'
$env:SPACEHUB_TEST_MYSQL_PORT = '3306'
$env:SPACEHUB_TEST_MYSQL_USER = 'root'
# Si hace falta, configura MYSQL_PWD solo en esta terminal; no lo guardes en Git.
node database/verificar-migraciones.cjs
```

### Perfil de despliegue opcional

Con `SPRING_PROFILES_ACTIVE=prod`, configura `SPACEHUB_DB_URL`,
`SPACEHUB_DB_USER`, `SPACEHUB_DB_PASSWORD` y `SPACEHUB_JWT_SECRET`.
El perfil exige una clave JWT persistente, usa cookies seguras bajo HTTPS y
desactiva la compatibilidad de contraseñas antiguas en texto plano. El inicio
local habitual conserva su funcionamiento.

## JWT y gestión de usuarios

ADMIN dispone de `/admin/usuarios` para listar cuentas, cambiar entre ADMIN, CLIENTE y PROPIETARIO y activar o desactivar usuarios. No puede quitarse su propio rol ni desactivar su cuenta. Los cambios de rol o estado revocan los JWT anteriores. Las cuentas desactivadas no pueden iniciar sesión ni usar sesiones web existentes.

La API REST requiere `Authorization: Bearer <token>`. Las cookies del login web no autorizan la API. El catálogo web `/servicios` permanece público; `/consulta-api` requiere sesión y obtiene un JWT mediante un POST protegido por CSRF. El cliente Node solicita correo y contraseña y conserva el token solo en memoria.

| Método | Endpoint | Uso |
| --- | --- | --- |
| POST | `/api/auth/login` | JSON con `correo` y `password`; devuelve `access_token`, `token_type` y `expires_in`. |
| GET | `/api/servicios` | Catálogo, con JWT. También disponible como `/api/v1/espacios`. |
| GET | `/api/v1/categorias` | Categorías, con JWT. |
| GET | `/api/reservas` | Solo las reservas del usuario del token. |
| POST | `/api/reservas` | Crea una solicitud con `servicioId`, `fecha`, `horaInicio` y `horaFin`. El usuario y el estado inicial se fijan en el servidor. |

Los tokens usan firma HS256, emisor `spacehub` y duración de una hora. Se validan la firma, vencimiento, cuenta activa y versión de revocación. Sin token, con uno alterado, vencido o revocado, la API responde 401; sin permisos, 403.

Prueba desde PowerShell con una cuenta web activa:

```powershell
$credencialesApi = Get-Credential -Message 'Cuenta web de SpaceHub'
$cuerpoApi = @{ correo = $credencialesApi.UserName; password = $credencialesApi.GetNetworkCredential().Password } | ConvertTo-Json
$accesoApi = Invoke-RestMethod http://localhost:8080/api/auth/login -Method Post -ContentType 'application/json' -Body $cuerpoApi
$cabecerasApi = @{ Authorization = "Bearer $($accesoApi.access_token)" }
Invoke-RestMethod http://localhost:8080/api/servicios -Headers $cabecerasApi
Invoke-RestMethod http://localhost:8080/api/reservas -Headers $cabecerasApi
Remove-Variable cuerpoApi,credencialesApi
```

Sin configuración adicional se genera una clave aleatoria al arrancar, por lo que reiniciar Spring invalida los tokens anteriores. Para conservar la clave entre arranques, configura `SPACEHUB_JWT_SECRET` con al menos 32 bytes aleatorios codificados en Base64 antes de iniciar Spring. No guardes esa clave en Git.

Para actualizar una base existente, ejecuta primero `database/migrations/V001_compatibilidad_y_version.sql` en MySQL Workbench. Es repetible y conserva datos. No vuelvas a importar el seed. Spring Boot solo valida el esquema.

Esta guía explica lo que implementamos y cómo ejecutar SpaceHub desde VS Code, PowerShell y MySQL Workbench en Windows.

## 1. Qué hicimos paso a paso

### Paso 1. Diseñar la base de datos

Creamos `spacehub_db` con ocho tablas y siete claves foráneas:

| Tabla | Función y relaciones |
| --- | --- |
| `roles` | ADMIN, CLIENTE y PROPIETARIO; un rol tiene muchos usuarios. |
| `usuarios` | Cuentas registradas; cada usuario pertenece a un rol. |
| `categorias` | Clasificación de los espacios; una categoría tiene muchos servicios. |
| `servicios` | Espacios de alquiler; cada espacio pertenece a una categoría. |
| `servicio_incluidos` | Comodidades de cada espacio, como WiFi. |
| `servicio_imagenes` | Fotografías por URL, asociadas a cada espacio. |
| `reservas` | Solicitudes relacionadas con un usuario y un espacio. |
| `mensajes_contacto` | Consultas recibidas y estado de atención. |

Definimos claves primarias autoincrementales, restricciones de integridad, correos y nombres de categoría únicos e importes `DECIMAL(10,2)`.

### Paso 2. Conectar Spring Boot con MySQL

Agregamos Spring Data JPA, Hibernate, MySQL Connector/J y Validation. Convertimos los modelos en entidades y creamos cinco repositorios.

La conexión usa variables de entorno en `src/main/resources/application.properties`. Hibernate tiene `ddl-auto=validate`: verifica el esquema sin crearlo ni modificarlo. Los scripts SQL se ejecutan manualmente.

### Paso 3. Reemplazar los datos en memoria

Sustituimos listas y contadores por repositorios JPA. Catálogo, filtros, destacados, usuarios, reservas y métricas ahora usan MySQL. Los datos permanecen después de reiniciar; el arranque no vuelve a insertar los ejemplos.

### Paso 4. Completar el CRUD de categorías

Implementamos registro, listado, edición y eliminación. Validamos campos, longitudes y nombres duplicados. No se permite eliminar categorías con espacios asociados.

### Paso 5. Completar el CRUD de espacios

Conectamos Nuevo Espacio al backend y agregamos listado, edición y eliminación. El formulario permite elegir una categoría existente, indicar precio y capacidad y gestionar fotos y comodidades.

- Fotos opcionales: una URL `http` o `https` por línea.
- Comodidades opcionales: una por línea, por ejemplo `bi-wifi|WiFi`.
- Un espacio con reservas no puede eliminarse.
- Los espacios sin fotos muestran un mensaje y no rompen el catálogo.

### Paso 6. Implementar usuarios y sesión

Agregamos validaciones de registro, login y cierre de sesión. Solo ADMIN accede a `/administracion` y `/admin/**`. Cada cliente ve únicamente sus reservas y las solicitudes se vinculan al usuario conectado.

Las cuentas nuevas y las cuentas del seed guardan la contraseña con hash BCrypt. Las cuentas antiguas en texto plano se convierten después de un login correcto, sin cambiar la contraseña de acceso. Los formularios POST usan protección CSRF y la sesión vence tras 30 minutos de inactividad.

PROPIETARIO conserva el acceso ordinario de cliente; su panel propio no está implementado. Se usa el módulo de criptografía de Spring Security; la integración completa de Spring Security y JWT queda para la entrega 4.

### Paso 7. Completar el CRUD de reservas

Agregamos listado administrativo, edición de fecha y horario, aprobación, rechazo y eliminación con confirmación.

- Las nuevas solicitudes deben comenzar en el futuro, según America/Lima.
- La reserva dura al menos una hora; no se admiten intervalos que crucen medianoche.
- Aprobar o reactivar una reserva exige un horario futuro y un espacio Disponible.
- Pendiente y Aprobada bloquean el horario; Rechazada lo libera.
- Se permiten intervalos consecutivos: 10:00–11:00 y 11:00–12:00.
- La comprobación de cruces usa transacciones y bloqueo del espacio para coordinar solicitudes simultáneas.
- Los importes se calculan con `BigDecimal` e incluyen minutos. A S/ 45.50 por hora, 90 minutos cuestan S/ 68.25.
- Cambiar fecha u horas recalcula el total con la tarifa actual; cambiar solo el estado conserva el importe.
- El indicador Total solicitado representa reservas no rechazadas, no pagos cobrados.

### Paso 8. Realizar la verificación final

Comprobamos persistencia, CRUD, sesiones, permisos, validaciones y solicitudes simultáneas. Corregimos la carga del rol al verificar la sesión, las tildes, la alineación de botones y el límite de importe de las reservas.

También validamos contacto. El formulario de contacto guarda mensajes en MySQL; ADMIN puede consultarlos y marcarlos como atendidos en `/admin/mensajes`. No envía correos.

Las pruebas automáticas usan H2 aislado. El resultado de cada ejecución queda en `target/surefire-reports/`. La revisión funcional con MySQL y la revisión visual deben comprobarse por separado.

## 2. Requisitos

- JDK 17 o superior. El proyecto está configurado para Java 17 y se verificó con JDK 24.
- MySQL 8.0.16 o posterior, para aplicar las restricciones CHECK.
- MySQL Workbench para importar y consultar la base.
- VS Code y una terminal PowerShell en la carpeta del proyecto.
- Internet durante la primera ejecución para descargar Maven y dependencias.

No necesitas instalar Maven por separado: el proyecto incluye `mvnw.cmd`.

Comprueba Java:

```powershell
java -version
```

Si falta Java o `JAVA_HOME`, configúralo según la carpeta real de tu JDK. Ejemplo:

```powershell
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-21'
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
```

## 3. Primera instalación de la base de datos

Este apartado se hace una sola vez en una instalación nueva. **Si ya importaste la base, pasa al apartado 4.**

1. Inicia MySQL como se explica en el apartado 4.
2. Abre Workbench y entra a tu conexión local.
3. Comprueba si existe `spacehub_db`. Si contiene datos propios, revisa su estructura antes de importar; estos scripts no son migraciones.
4. Abre y ejecuta completo [01_schema.sql](01_schema.sql): crea la base y las ocho tablas.
5. Ejecuta [02_seed.sql](02_seed.sql) una sola vez sobre las tablas vacías: carga los ejemplos. Si falla, ejecuta `ROLLBACK;` en esa misma conexión y revisa el error antes de continuar.
6. Ejecuta [03_verify.sql](03_verify.sql): muestra tablas, cantidades y relaciones.

En Workbench puedes ejecutar el archivo completo con Ctrl + Shift + Enter, sin una selección parcial.

| Tabla | Cantidad inicial |
| --- | ---: |
| roles | 3 |
| usuarios | 4 |
| categorias | 4 |
| servicios | 6 |
| servicio_incluidos | 30 |
| servicio_imagenes | 18 |
| reservas | 3 |
| mensajes_contacto | 0 |

Deben existir ocho tablas y siete claves foráneas. Las cantidades cambian si ya hiciste pruebas. Los campos y relaciones están definidos en `01_schema.sql`.

**No vuelvas a ejecutar el seed para encender la web.** Puede provocar errores de IDs duplicados. `IF NOT EXISTS` del esquema tampoco actualiza tablas preexistentes.

## 4. Encender MySQL

El nombre del servicio depende de tu instalación. Búscalo con `Get-Service -Name '*mysql*'`. Si se llama `MYSQL80`, abre PowerShell como administrador y ejecuta:

```powershell
Get-Service -Name MYSQL80
Start-Service -Name MYSQL80
Get-Service -Name MYSQL80
```

Debe aparecer `Running`. Si ya estaba encendido, no necesitas iniciarlo otra vez.

En otro equipo el nombre puede variar. Búscalo con:

```powershell
Get-Service -Name '*mysql*'
```

Utiliza el nombre correspondiente a ese equipo. Los permisos de administrador son para iniciar el servicio; no necesitas ejecutar VS Code como administrador.

## 5. Ejecutar SpaceHub desde VS Code

### 5.1 Abrir la carpeta correcta

Abre la carpeta del proyecto y selecciona Terminal → New Terminal. Debes estar donde aparecen `pom.xml`, `mvnw.cmd` y `src`.

Compruébalo con:

```powershell
Get-Location
Test-Path .\pom.xml
Test-Path .\mvnw.cmd
```

Los dos últimos comandos deben devolver `True`.

### 5.2 Configurar la conexión e iniciar

Copia este bloque completo **sin agregar comillas alrededor del bloque**:

```powershell
$env:SPACEHUB_DB_USER = 'root'
$credencialSpaceHub = Get-Credential -UserName $env:SPACEHUB_DB_USER -Message 'Acceso a MySQL'
$env:SPACEHUB_DB_PASSWORD = $credencialSpaceHub.GetNetworkCredential().Password
.\mvnw.cmd spring-boot:run
```

Introduce la contraseña de MySQL que utilizas en Workbench. **Las credenciales de MySQL son distintas de las de la web:** aquí no debes introducir `admin@spacehub.pe` ni `admin123`.

Si usas otro usuario MySQL, cambia `root`. La contraseña se mantiene en el entorno de esta terminal y del proceso Java, sin guardarse en `application.properties`.

La dirección predeterminada de la base es `jdbc:mysql://localhost:3306/spacehub_db`. Si tu conexión usa otro puerto, configúralo antes de arrancar. Ejemplo para 3307:

```powershell
$env:SPACEHUB_DB_URL = 'jdbc:mysql://localhost:3307/spacehub_db'
```

### 5.3 Esperar el arranque y abrir la web

Espera mensajes similares a:

```text
Initialized JPA EntityManagerFactory
Tomcat started on port 8080
Started MarcosDesarrolloWebApplication
```

Abre **http://localhost:8080/** y deja abierta la terminal de Java. Desde otra terminal también puedes abrirla con:

```powershell
Start-Process 'http://localhost:8080/'
```

## 6. Cuentas de demostración

Estas cuentas son para pruebas locales y funcionan si sus datos están cargados y no cambiaste las contraseñas.

| Cuenta | Correo | Contraseña |
| --- | --- | --- |
| Administrador del seed | `admin@spacehub.pe` | `admin123` |
| Cliente del seed | `gerardo@correo.com` | `demo12345` |

En una instalación nueva usa el cliente del seed o registra una cuenta en `/registro`.

Al entrar correctamente, una contraseña antigua puede convertirse a hash en MySQL. Sigue usando la contraseña original para iniciar sesión, nunca el hash.

## 7. Rutas y comprobación funcional

| Dirección | Función y acceso |
| --- | --- |
| http://localhost:8080/ | Inicio público |
| http://localhost:8080/servicios | Catálogo público |
| http://localhost:8080/registro | Crear cuenta |
| http://localhost:8080/login | Iniciar sesión |
| http://localhost:8080/reservas | Historial de la cuenta conectada |
| http://localhost:8080/administracion | Panel ADMIN |
| http://localhost:8080/admin/categorias | CRUD de categorías, solo ADMIN |
| http://localhost:8080/admin/servicios | CRUD de espacios, solo ADMIN |
| http://localhost:8080/admin/reservas | CRUD de reservas, solo ADMIN |
| http://localhost:8080/contacto | Formulario de contacto que guarda consultas |

Prueba recomendada:

1. Entra como administrador y comprueba la gestión de categorías, espacios, reservas, usuarios y mensajes.
2. Registra una categoría y un espacio de prueba. Edítalos y verifica los cambios en Workbench.
3. Pulsa Salir e inicia sesión como cliente.
4. Solicita una reserva futura desde el detalle de un espacio Disponible.
5. Comprueba que aparece en tu historial. Intenta reservar el mismo espacio con un horario cruzado: debe bloquearse.
6. Entra como administrador, aprueba o rechaza la solicitud y comprueba el cambio desde el cliente.
7. Reinicia Spring Boot y verifica que los datos permanecen.

Consultas de comprobación en Workbench:

```sql
USE spacehub_db;
SELECT id, nombre FROM categorias ORDER BY id;
SELECT id, nombre, precio_por_hora FROM servicios ORDER BY id;
SELECT r.id, u.correo, s.nombre, r.fecha, r.hora_inicio,
       r.hora_fin, r.total, r.estado
FROM reservas r
JOIN usuarios u ON u.id = r.usuario_id
JOIN servicios s ON s.id = r.servicio_id
ORDER BY r.id DESC;
```

Utiliza registros de prueba para las eliminaciones. Las categorías con espacios y los espacios con reservas están protegidos por sus dependencias.

## 8. Detener y volver a ejecutar

Para detener Spring Boot, pulsa Ctrl + C en la terminal de Java y espera a recuperar el indicador de PowerShell.

En la misma terminal, las variables de conexión siguen disponibles y basta con:

```powershell
.\mvnw.cmd spring-boot:run
```

Si cierras la terminal o VS Code, repite el bloque de credenciales del apartado 5.2. Si reinicias Windows, comprueba también que MySQL esté iniciado.

Al terminar puedes limpiar las credenciales de esa terminal:

```powershell
Remove-Item Env:SPACEHUB_DB_PASSWORD -ErrorAction SilentlyContinue
Remove-Variable credencialSpaceHub -ErrorAction SilentlyContinue
```

Detener Spring Boot no detiene MySQL. Si necesitas apagar el servicio y no lo usan otras aplicaciones, ejecuta `Stop-Service -Name MYSQL80` desde PowerShell como administrador.

## 9. Ejecutar pruebas y generar el JAR

Desde la carpeta que contiene `pom.xml`:

```powershell
.\mvnw.cmd test
```

Para ejecutar las pruebas y generar el paquete:

```powershell
.\mvnw.cmd verify
```

Las pruebas usan H2 en memoria: no requieren credenciales de MySQL ni modifican tu base local. Los resultados quedan en `target/surefire-reports/`.

Con `BUILD SUCCESS` se genera `target/spacehub-0.0.1-SNAPSHOT.jar`. Para ejecutarlo, detén primero la instancia anterior y configura las variables de MySQL del apartado 5.2. Luego, en lugar de ejecutar Maven, usa:

```powershell
java -jar .\target\spacehub-0.0.1-SNAPSHOT.jar
```

## 10. Solución de errores frecuentes

| Error o síntoma | Qué revisar |
| --- | --- |
| No se puede iniciar `MYSQL80` por permisos | Abre PowerShell como administrador para iniciar el servicio. |
| `Access denied for user` | Revisa usuario y contraseña de MySQL; repite el bloque de credenciales. |
| `Communications link failure` | Comprueba servicio MySQL, host y puerto. |
| `Unknown database` o `Schema-validation` | Revisa la importación del esquema y que la conexión apunte a `spacehub_db`. No borres tablas sin revisar el error. |
| `Port 8080 already in use` | Detén la instancia anterior con Ctrl + C. No inicies dos copias en el mismo puerto. |
| `ERR_CONNECTION_REFUSED` | Espera a que Tomcat arranque y comprueba que Java siga ejecutándose. Recarga o abre el navegador externo. |
| Acceso 403 | Puede ser falta de permisos o un formulario con token vencido. Usa el rol correcto y recarga el formulario. |
| Redirección al login | La ruta requiere sesión o la sesión venció. Inicia sesión nuevamente. |
| IDs duplicados al cargar el seed | Ya se importaron los ejemplos. No repitas el seed sobre la base existente. |
| No aparecen reservas anteriores | `/reservas` muestra solo las propias. ADMIN puede ver todas desde `/admin/reservas`. |
| Cambios visuales antiguos | Recarga con Ctrl + F5; si cambió Java, reinicia la aplicación. |
| Maven no puede usar su repositorio local | Revisa permisos de `.m2` o usa la alternativa indicada debajo. |

Alternativa para indicar explícitamente la caché Maven del usuario actual:

```powershell
.\mvnw.cmd "-Dmaven.repo.local=$env:USERPROFILE/.m2/repository" spring-boot:run
```

Si persiste un error, revisa el primer mensaje `ERROR` y la sección `Caused by` de la terminal. No vuelvas a importar toda la base como primer intento.

## 11. Alcance y entrega

El avance incluye MySQL, ocho tablas relacionadas, JPA/Hibernate, gestión de categorías, espacios, reservas, usuarios y mensajes, validaciones, sesiones y pruebas. Incluye contacto persistido y panel de propietarios para publicar espacios y gestionar sus solicitudes. No incluye pagos, notificaciones por correo ni recuperación de contraseña.

La entrega debe acompañarse del código, los tres scripts SQL, el informe actualizado, el diagrama EER y las capturas de CRUD y validaciones. La preparación de esos documentos y la actualización del repositorio se comprueban por separado: generar el JAR no publica cambios en GitHub.

## 12. Consultas con DTO y listas en cascada (rúbrica del tercer avance)

### Qué se agregó

- `/servicios`: consulta pública con dos desplegables relacionados, Categoría → Espacio. Conserva la búsqueda de texto sobre las tarjetas visibles y los enlaces antiguos por nombre de categoría.
- `/admin/reservas`: consulta exclusiva para ADMIN, con Categoría → Espacio y un listado que combina reservas, usuarios, espacios y categorías.
- `ReservaListadoDTO`: contiene únicamente los campos necesarios para el listado: código, cliente, correo, espacio, categoría, fecha, horario, total y estado.
- `ReservaRepository.consultarListado`: usa JPQL con `JOIN` y `select new` para construir el DTO directamente desde la consulta. El controlador entrega esos DTO a Thymeleaf.

### Cómo funciona la cascada

Al seleccionar una categoría, JavaScript descarta el espacio anterior y envía el formulario GET. Spring consulta los espacios de esa categoría en MySQL y vuelve a mostrar la página con el segundo desplegable actualizado. Después se elige un espacio y se pulsa **Consultar**. **Limpiar** vuelve al listado completo.

La cascada usa recarga de página, no AJAX. Ambas páginas comparten el fragmento `fragments/filtros-espacios.html` y `js/filtros-espacios.js`. Si JavaScript está deshabilitado, primero se pulsa Limpiar, luego se selecciona una categoría y se pulsa Consultar para cargar los espacios.

El servidor rechaza con HTTP 400 una categoría inexistente, un espacio sin categoría o un espacio que no pertenece a la categoría elegida. Una categoría vacía muestra un mensaje y un listado sin resultados. El acceso administrativo mantiene la comprobación de sesión y rol.

### Secuencia para exponer

1. Abrir el catálogo, elegir una categoría y comprobar que el segundo desplegable contiene solo sus espacios.
2. Elegir un espacio, pulsar Consultar y mostrar que las tarjetas quedan filtradas. Cambiar de categoría y comprobar que se descarta el espacio anterior.
3. Iniciar sesión como ADMIN y entrar en Panel Admin → Reservas. Repetir la cascada y mostrar cliente, correo, espacio, categoría y total en el listado.
4. Mostrar `ReservaListadoDTO.java`, la consulta en `ReservaRepository.java`, el método `consultarListado` de `ReservaService` y el método `listar` de `AdminReservaController`.
5. Explicar: Entidades = tablas y relaciones; DTO = datos de salida del listado; formularios = datos de entrada y validaciones.

Para esta rama ejecuta la migracion V001 antes de reiniciar Spring Boot. No vuelvas a importar el seed.

La prueba `consultasConDtoYCascadasEnDosPaginas` cubre los datos del DTO, filtros de ambas páginas, categorías vacías, combinaciones inválidas, enlaces anteriores y acceso público/administrativo. Se ejecuta junto con las pruebas existentes mediante `mvnw.cmd verify`.

La revisión automática incluye DTO, filtros, permisos, reglas de reservas y validaciones. Consulta el resultado actualizado en `target/surefire-reports/` después de ejecutar `mvnw.cmd verify`.

### Ejecutar directamente desde esta carpeta del proyecto

Abre en VS Code la carpeta que contiene `pom.xml`, `src`, `database` y `mvnw.cmd`. En su terminal ejecuta:

```powershell
.\iniciar-spacehub.ps1
```

El lanzador pide las credenciales de MySQL y ejecuta `mvnw.cmd spring-boot:run` desde su propia carpeta. Compila y utiliza el código de este proyecto. Mantén la terminal abierta; Ctrl+C detiene la aplicación. No requiere copias de trabajo ni un JAR en otra carpeta.

## Revisión de coherencia del proyecto

- La duración mínima de una hora se comprueba en el formulario, el cálculo del navegador y el servicio de reservas.
- Las reservas pasadas o de espacios ocupados no se pueden aprobar ni reactivar. Se pueden rechazar para conservar el historial.
- La búsqueda del catálogo ignora tildes y muestra un aviso cuando no encuentra coincidencias.
- Las pantallas de error 400, 403, 404 y 500 ofrecen una salida a la navegación.
- El registro permite crear cuentas CLIENTE o PROPIETARIO; el propietario publica sus espacios y el administrador revisa las consultas de contacto.
- El seed incluye hashes BCrypt. Esto solo afecta a instalaciones nuevas: no vuelvas a importarlo sobre datos existentes. Las cuentas antiguas mantienen la migración al iniciar sesión.
- Las pruebas de reservas usan fechas relativas para que no dejen de funcionar al cambiar el calendario.

Las pruebas de JavaScript pueden ejecutarse con Node.js 18 o superior:

```powershell
node --test src/test/js/interfaz.test.cjs cliente-api/server.test.cjs cliente-api/interfaz.test.cjs
```

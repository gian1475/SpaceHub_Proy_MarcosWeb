# Mejoras de Avance-Rod-2

Se conserva Java 17, Spring Boot, Spring MVC, Spring Data JPA, Spring Security,
Thymeleaf, MySQL y el cliente Node sin dependencias npm. No se agregaron frameworks.

## Registro de trabajo y motivo

1. Se verificaron las pruebas existentes antes de refactorizar: línea base Java y seis pruebas JavaScript correctas.
2. Se escribieron regresiones para la separación de solicitudes, el desacoplamiento de contacto y los formularios antiguos. Fallaron antes de las correcciones.
3. Se separaron solicitud de reserva y edición administrativa mediante un formulario de horario compartido. Un cliente ya no tiene campos administrativos en su contrato.
4. Se centralizaron las reglas y el formato de horarios. Los estados y roles tienen tipos y validación compartidos, conservando los textos SQL y HTML existentes.
5. Se retiró `Model` de las consultas y se trasladó el binding a la capa web. La entidad de contacto recibe valores, no un formulario. Los errores de aplicación se traducen a HTTP en un único controlador de errores.
6. Los DTO de la API se construyen dentro de transacciones de servicio. Los controladores REST ya no abren transacciones para recorrer relaciones JPA.
7. Se añadió control optimista de versión a espacios y un campo oculto en su formulario. Un formulario desactualizado se rechaza y conserva la edición confirmada.
8. Se eliminó el segundo bloqueo de reserva al cambiar estados como propietario. Se mantienen los bloqueos existentes para evitar horarios cruzados.
9. Se paginaron los listados web de catálogo, espacios y reservas a 20 registros. Los enlaces conservan filtros. El panel carga solo 20 registros recientes y conserva los indicadores globales. La búsqueda de tarjetas actúa sobre la página visible.
10. Se cargan relaciones singulares mediante fetch/entity graphs y se agrupan las cargas de fotos y comodidades. No se paginan joins de colecciones.
11. Los getters monetarios y la suma del panel devuelven `BigDecimal`. Los constructores antiguos con `double` se conservan para compatibilidad de los datos de prueba; el cálculo de reservas usa `BigDecimal`.
12. Se sustituyó el DDL automático del arranque por una migración SQL explícita y repetible. Se probaron instalación, actualización, conservación de datos, repetición y restricciones sobre MySQL 8.0.44 en una instancia temporal aislada.
13. Las 28 pruebas de integración originales se distribuyeron entre autenticación, reservas y catálogo, compartiendo únicamente la preparación. Se añadieron pruebas unitarias y de integración para las mejoras.
14. Se añadió el perfil opcional `prod`: exige credenciales y clave JWT configuradas, activa caché de plantillas y cookie segura, y desactiva el login con claves antiguas en texto plano.

## Verificación

```powershell
.\mvnw.cmd verify
node --test src/test/js/interfaz.test.cjs cliente-api/server.test.cjs cliente-api/interfaz.test.cjs
```

La prueba MySQL está documentada en `database/README.md`. No usa la base personal.
Resultado final: **37 pruebas Java y 6 JavaScript correctas**, más los dos
escenarios de instalación y actualización en MySQL 8.0.44, sin errores.
Los tests MVC comprueban respuestas y renderizado de Thymeleaf; no sustituyen una
revisión visual manual en navegador.

Las herramientas `crapper`, `dryer` y `mutator` no estaban disponibles. No se
atribuyen métricas CRAP, índices de similitud ni resultados de mutación.

## Decisiones de alcance

- La migración es manual para mantener el stack y el flujo básico con Workbench.
- Los endpoints REST mantienen sus alias, formato JSON y listas existentes para no romper los dos consumidores. La paginación se aplica a los listados web.
- La compatibilidad de contraseñas antiguas sigue habilitada en desarrollo; el perfil `prod` la desactiva. Las cuentas antiguas deben migrarse o restablecerse antes de usar ese perfil.
- Las vistas siguen siendo Thymeleaf; los únicos ajustes funcionales son paginación, importes decimales y versión del formulario.
- Esta rama debe revisarse antes de integrarla en `main`.

## Glosario

- Espacio: entidad `Servicio`, publicada en el catálogo y con tarifa por hora.
- Reserva: solicitud de un usuario para un horario de un espacio.
- Pendiente y Aprobada: ocupan el horario. Rechazada: libera el horario.
- Disponible: admite solicitudes nuevas. Ocupado: impide nuevas solicitudes.
- Propietario: usuario que gestiona sus espacios y sus solicitudes recibidas.

## Segunda revisión: simplificación

- Se retiraron las variantes sin uso de consultas de catálogo y reservas del propietario, junto con sus métodos de repositorio.
- Se unificaron los accesos monetarios en `total` y `precioPorHora`, conservando `BigDecimal` y actualizando Java y Thymeleaf.
- El constructor de reserva recibe directamente usuario, espacio e importe decimal. Se eliminaron los campos temporales de nombre y correo: los datos provienen del usuario asociado.
- Las pruebas reutilizan la creación de espacios con valores comunes y el cliente MVC sin sesión. Se conservan las 37 pruebas Java.
- Se centralizó el mensaje de edición desactualizada. Se mantuvieron los controladores separados: fusionarlos habría añadido complejidad a los permisos para un ahorro pequeño.
- Se verificó la línea base y después la simplificación: `mvnw.cmd verify` y las seis pruebas JavaScript pasan. No se modificó el esquema SQL.
- El Java de aplicación pasa de 3.476 a 3.453 líneas (23 menos). El beneficio principal es retirar caminos, campos y accesos duplicados; no se comprimieron instrucciones para reducir el conteo.

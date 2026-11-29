package com.spacehub;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

class CatalogoIntegracionTests extends SpacehubTestBase {

    @Test
    @org.springframework.transaction.annotation.Transactional
    void listadosWebPaginanSinOcultarLaPaginaSiguiente() throws Exception {
        var categoria = new com.spacehub.model.Categoria(null, "Paginacion", "bi-house", "");
        entityManager.persist(categoria);
        for (int i = 0; i < 21; i++) {
            crearEspacio("Espacio " + i, categoria, 25.50, 10);
        }
        entityManager.flush();
        assertEquals(20, servicioService.listarPagina(0).getNumberOfElements());
        assertEquals(1, servicioService.listarPagina(1).getNumberOfElements());
        mvc.perform(get("/admin/servicios").param("pagina", "1"))
            .andExpect(status().isOk())
            .andExpect(model().attribute("servicios", org.hamcrest.Matchers.hasSize(1)))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("Anterior")));
        mvc.perform(get("/servicios").param("categoriaId", categoria.getId().toString()))
            .andExpect(status().isOk())
            .andExpect(model().attribute("servicios", org.hamcrest.Matchers.hasSize(20)))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("Siguiente")));
    }

    @Test
    @org.springframework.transaction.annotation.Transactional
    void formularioAntiguoNoSobrescribeCambiosPersistidos() {
        var espacio = espacioParaRevision();
        var primero = servicioService.formulario(espacio.getId());
        var antiguo = servicioService.formulario(espacio.getId());
        primero.setNombre("Cambio confirmado");
        servicioService.guardar(primero);
        assertThrows(org.springframework.dao.OptimisticLockingFailureException.class, () ->
            servicioService.guardar(antiguo)
        );
        assertEquals("Cambio confirmado", espacio.getNombre());
    }

    @Test
    @org.springframework.transaction.annotation.Transactional
    void contactoPersisteEscapaContenidoYRestringeBandeja() throws Exception {
        long antes = mensajesContacto.count();
        mvc.perform(
            org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/contacto")
                .param("nombre", "Persona Prueba")
                .param("correo", "consulta@example.com")
                .param("motivo", "soporte")
                .param("mensaje", "Consulta <script>alert('x')</script> de prueba")
        ).andExpect(
            org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl(
                "/contacto"
            )
        );
        org.junit.jupiter.api.Assertions.assertEquals(antes + 1, mensajesContacto.count());
        var mensaje = mensajesContacto
            .findAll(
                org.springframework.data.domain.Sort.by(
                    org.springframework.data.domain.Sort.Direction.DESC,
                    "id"
                )
            )
            .get(0);
        mvc.perform(
            org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(
                "/admin/mensajes"
            )
        )
            .andExpect(
                org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk()
            )
            .andExpect(
                org.springframework.test.web.servlet.result.MockMvcResultMatchers.content().string(
                    org.hamcrest.Matchers.containsString("&lt;script&gt;")
                )
            );
        mvc.perform(
            org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(
                "/admin/mensajes/{id}/estado",
                mensaje.getId()
            ).param("atendido", "true")
        ).andExpect(
            org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl(
                "/admin/mensajes"
            )
        );
        org.junit.jupiter.api.Assertions.assertTrue(mensaje.isAtendido());
        mvc.perform(
            org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(
                "/admin/mensajes"
            ).param("atendido", "false")
        ).andExpect(
            org.springframework.test.web.servlet.result.MockMvcResultMatchers.content().string(
                org.hamcrest.Matchers.not(
                    org.hamcrest.Matchers.containsString("consulta@example.com")
                )
            )
        );
        var libre = sinSesion();
        libre
            .perform(
                org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(
                    "/admin/mensajes"
                )
            )
            .andExpect(
                org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl(
                    "/login"
                )
            );
    }

    @Test
    @org.springframework.transaction.annotation.Transactional
    void propietariosGestionanSoloSusEspaciosYSolicitudes() throws Exception {
        var rol = new com.spacehub.model.Rol(null, "PROPIETARIO");
        entityManager.persist(rol);
        var dueno = new com.spacehub.model.Usuario(
            null,
            "Dueno",
            "Uno",
            "dueno1@example.com",
            "999000000",
            "demo12345",
            rol
        );
        var otro = new com.spacehub.model.Usuario(
            null,
            "Dueno",
            "Dos",
            "dueno2@example.com",
            "999000001",
            "demo12345",
            rol
        );
        entityManager.persist(dueno);
        entityManager.persist(otro);
        var espacio = espacioParaRevision();
        espacio.setPropietario(dueno);
        entityManager.flush();
        var sesion = new org.springframework.mock.web.MockHttpSession();
        sesion.setAttribute("usuarioId", dueno.getId());
        sesion.setAttribute("versionSesion", dueno.getVersionToken());
        sesion.setAttribute("csrf", "propietario-token");
        var propietario =
            org.springframework.test.web.servlet.setup.MockMvcBuilders.webAppContextSetup(
                webContext
            )
                .apply(
                    org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity()
                )
                .defaultRequest(
                    org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/")
                        .session(sesion)
                        .param("_csrf", "propietario-token")
                )
                .build();
        for (String ruta : java.util.List.of(
            "/propietario",
            "/propietario/espacios/nuevo",
            "/propietario/espacios/editar/" + espacio.getId(),
            "/propietario/reservas"
        ))
            propietario
                .perform(
                    org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(ruta)
                )
                .andExpect(
                    org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk()
                );
        propietario
            .perform(
                org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(
                    "/propietario/espacios/guardar"
                )
                    .param("nombre", "Publicacion propia")
                    .param("categoriaId", espacio.getCategoria().getId().toString())
                    .param("distrito", "Lima")
                    .param("direccion", "Av Prueba 123")
                    .param("precioPorHora", "40.50")
                    .param("capacidad", "10")
                    .param("estado", "Disponible")
                    .param("propietario.id", otro.getId().toString())
            )
            .andExpect(
                org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl(
                    "/propietario"
                )
            );
        var publicado = servicioService
            .listarPropios(dueno.getId())
            .stream()
            .filter(s -> s.getNombre().equals("Publicacion propia"))
            .findFirst()
            .orElseThrow();
        org.junit.jupiter.api.Assertions.assertEquals(
            dueno.getId(),
            publicado.getPropietario().getId()
        );
        var reserva = reservaService.crearReserva(
            espacio.getId(),
            adminPruebas,
            java.time.LocalDate.now(java.time.ZoneId.of("America/Lima")).plusDays(3),
            java.time.LocalTime.of(10, 0),
            java.time.LocalTime.of(11, 0)
        );
        propietario
            .perform(
                org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(
                    "/propietario/reservas"
                )
            )
            .andExpect(
                org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk()
            );
        propietario
            .perform(
                org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(
                    "/propietario/reservas/{id}/estado",
                    reserva.getId()
                ).param("estado", "Aprobada")
            )
            .andExpect(
                org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl(
                    "/propietario/reservas"
                )
            );
        org.junit.jupiter.api.Assertions.assertEquals("Aprobada", reserva.getEstado());
        propietario
            .perform(
                org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(
                    "/admin/mensajes"
                )
            )
            .andExpect(
                org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isForbidden()
            );
        sesion.setAttribute("usuarioId", otro.getId());
        propietario
            .perform(
                org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(
                    "/propietario/espacios/editar/{id}",
                    espacio.getId()
                )
            )
            .andExpect(
                org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isForbidden()
            );
        propietario
            .perform(
                org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(
                    "/propietario/espacios/guardar"
                ).param("id", espacio.getId().toString())
            )
            .andExpect(
                org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isForbidden()
            );
        propietario
            .perform(
                org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(
                    "/propietario/espacios/eliminar/{id}",
                    espacio.getId()
                )
            )
            .andExpect(
                org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isForbidden()
            );
        propietario
            .perform(
                org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(
                    "/propietario/reservas/{id}/estado",
                    reserva.getId()
                ).param("estado", "Rechazada")
            )
            .andExpect(
                org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isForbidden()
            );
        org.junit.jupiter.api.Assertions.assertEquals("Aprobada", reserva.getEstado());
        sesion.setAttribute("usuarioId", adminPruebas);
        propietario
            .perform(
                org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(
                    "/propietario"
                )
            )
            .andExpect(
                org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isForbidden()
            );
    }

    @Test
    void paginasConMenuPersonalizadoNoSeGuardanEnCache() throws Exception {
        for (String ruta : java.util.List.of(
            "/",
            "/servicios",
            "/consulta-api",
            "/administracion"
        )) {
            mvc.perform(
                org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(ruta)
            )
                .andExpect(
                    org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk()
                )
                .andExpect(
                    org.springframework.test.web.servlet.result.MockMvcResultMatchers.header().string(
                        "Cache-Control",
                        org.hamcrest.Matchers.containsString("no-store")
                    )
                );
        }
    }

    @Test
    void contactoValidaCamposYGuardaMensaje() throws Exception {
        mvc.perform(
            org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/contacto")
        ).andExpect(
            org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk()
        );
        mvc.perform(
            org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/contacto")
                .param("nombre", " ")
                .param("correo", "invalido")
                .param("motivo", "inventado")
                .param("mensaje", "corto")
        ).andExpect(
            org.springframework.test.web.servlet.result.MockMvcResultMatchers.model().attributeHasFieldErrors(
                "contactoForm",
                "nombre",
                "correo",
                "motivo",
                "mensaje"
            )
        );
        mvc.perform(
            org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/contacto")
                .param("nombre", "Cliente Prueba")
                .param("correo", "cliente@example.com")
                .param("motivo", "reserva")
                .param("mensaje", "Consulta de disponibilidad de un espacio.")
        )
            .andExpect(
                org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl(
                    "/contacto"
                )
            )
            .andExpect(
                org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash().attribute(
                    "mensaje",
                    "Mensaje recibido. El administrador revisará tu consulta."
                )
            );
    }

    @Test
    @org.springframework.transaction.annotation.Transactional
    void crudCategoriasConValidacionesYDependencias() throws Exception {
        var post = org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(
            "/admin/categorias/guardar"
        )
            .param("nombre", "  Categoria CRUD  ")
            .param("icono", "bi-building")
            .param("descripcion", "Descripcion de prueba");
        mvc.perform(post).andExpect(
            org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl(
                "/admin/categorias"
            )
        );
        entityManager.flush();
        var categoria = entityManager
            .createQuery(
                "select c from Categoria c where c.nombre = :nombre",
                com.spacehub.model.Categoria.class
            )
            .setParameter("nombre", "Categoria CRUD")
            .getSingleResult();
        Long id = categoria.getId();
        mvc.perform(
            org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(
                "/admin/categorias"
            )
        )
            .andExpect(
                org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk()
            )
            .andExpect(
                org.springframework.test.web.servlet.result.MockMvcResultMatchers.content().string(
                    org.hamcrest.Matchers.containsString("Categoria CRUD")
                )
            );
        for (String ruta : java.util.List.of(
            "/admin/categorias/nueva",
            "/admin/categorias/editar/" + id
        )) {
            mvc.perform(
                org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(ruta)
            ).andExpect(
                org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk()
            );
        }
        mvc.perform(
            org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(
                "/admin/categorias/guardar"
            ).param("nombre", "categoria crud")
        ).andExpect(
            org.springframework.test.web.servlet.result.MockMvcResultMatchers.model().attributeHasFieldErrors(
                "categoria",
                "nombre"
            )
        );
        mvc.perform(
            org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(
                "/admin/categorias/guardar"
            )
                .param("nombre", "  ")
                .param("icono", "clase invalida")
                .param("descripcion", "x".repeat(201))
        ).andExpect(
            org.springframework.test.web.servlet.result.MockMvcResultMatchers.model().attributeHasFieldErrors(
                "categoria",
                "nombre",
                "icono",
                "descripcion"
            )
        );
        mvc.perform(
            org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(
                "/admin/categorias/guardar"
            )
                .param("id", id.toString())
                .param("nombre", "Categoria CRUD")
                .param("icono", "bi-laptop")
                .param("descripcion", "Editada")
        ).andExpect(
            org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl(
                "/admin/categorias"
            )
        );
        entityManager.clear();
        categoria = entityManager.find(com.spacehub.model.Categoria.class, id);
        org.junit.jupiter.api.Assertions.assertEquals("Editada", categoria.getDescripcion());
        mvc.perform(
            org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(
                "/admin/categorias/eliminar/" + id
            )
        ).andExpect(
            org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isMethodNotAllowed()
        );
        var servicio = crearEspacio("Espacio dependiente", categoria, 20, 5);
        entityManager.flush();
        mvc.perform(
            org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(
                "/admin/categorias/eliminar/" + id
            )
        ).andExpect(
            org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash().attribute(
                "error",
                "No se puede eliminar la categoría porque tiene espacios asociados."
            )
        );
        org.junit.jupiter.api.Assertions.assertNotNull(
            entityManager.find(com.spacehub.model.Categoria.class, id)
        );
        entityManager.remove(servicio);
        entityManager.flush();
        mvc.perform(
            org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(
                "/admin/categorias/eliminar/" + id
            )
        ).andExpect(
            org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash().attribute(
                "mensaje",
                "Categoría eliminada correctamente."
            )
        );
        entityManager.clear();
        org.junit.jupiter.api.Assertions.assertNull(
            entityManager.find(com.spacehub.model.Categoria.class, id)
        );
        mvc.perform(
            org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(
                "/admin/categorias/editar/" + id
            )
        ).andExpect(
            org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isNotFound()
        );
    }

    @Test
    @org.springframework.transaction.annotation.Transactional
    void serviciosConsultanYGuardanEnBaseDeDatos() throws Exception {
        entityManager.persist(new com.spacehub.model.Rol(null, "CLIENTE"));
        var categoria = new com.spacehub.model.Categoria(
            null,
            "Categoria BD",
            "bi-house",
            "Prueba"
        );
        entityManager.persist(categoria);
        var servicio = new com.spacehub.model.Servicio(
            null,
            "Espacio desde BD",
            categoria,
            "Lima",
            "Direccion",
            "",
            45.50,
            10,
            "Disponible",
            "Prueba",
            "Detalle",
            new java.util.ArrayList<>(),
            null
        );
        var imagen = new com.spacehub.model.ServicioImagen();
        imagen.setUrl("https://example.com/prueba.jpg");
        servicio.setImagenesPersistidas(java.util.List.of(imagen));
        entityManager.persist(servicio);
        entityManager.flush();
        entityManager.clear();
        org.junit.jupiter.api.Assertions.assertTrue(
            usuarioService.registrarUsuario(
                "Nuevo",
                "Cliente",
                " Nuevo@Example.com ",
                "999000000",
                "cliente",
                "demo12345"
            )
        );
        org.junit.jupiter.api.Assertions.assertFalse(
            usuarioService.registrarUsuario(
                "Otro",
                "Cliente",
                "NUEVO@example.com",
                "999000000",
                "cliente",
                "demo12345"
            )
        );
        org.junit.jupiter.api.Assertions.assertTrue(
            usuarioService.validarLogin("NUEVO@example.com", "demo12345").isPresent()
        );
        org.junit.jupiter.api.Assertions.assertTrue(
            usuarioService.validarLogin("nuevo@example.com", "incorrecta").isEmpty()
        );
        mvc.perform(
            org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(
                "/servicios"
            ).param("categoria", "categoria bd")
        ).andExpect(
            org.springframework.test.web.servlet.result.MockMvcResultMatchers.model().attribute(
                "servicios",
                org.hamcrest.Matchers.hasSize(1)
            )
        );
        org.junit.jupiter.api.Assertions.assertEquals(
            "Espacio desde BD",
            servicioService.obtenerDestacados().get(0).getNombre()
        );
        var fecha = java.time.LocalDate.now(java.time.ZoneId.of("America/Lima")).plusDays(30);
        var inicio = java.time.LocalTime.of(10, 0);
        var fin = java.time.LocalTime.of(11, 30);
        var reserva = reservaService.crearReserva(
            servicio.getId(),
            usuarioService.validarLogin("nuevo@example.com", "demo12345").orElseThrow().getId(),
            fecha,
            inicio,
            fin
        );
        entityManager.flush();
        entityManager.clear();
        var guardada = entityManager.find(com.spacehub.model.Reserva.class, reserva.getId());
        org.junit.jupiter.api.Assertions.assertEquals(
            new java.math.BigDecimal("68.25"),
            guardada.getTotal()
        );
        org.junit.jupiter.api.Assertions.assertEquals("Nuevo Cliente", guardada.getClienteNombre());
        org.junit.jupiter.api.Assertions.assertEquals(1, reservaService.obtenerTotalReservas());
        org.junit.jupiter.api.Assertions.assertEquals(
            1,
            reservaService.obtenerReservasPendientesCount()
        );
        org.junit.jupiter.api.Assertions.assertEquals(
            new java.math.BigDecimal("68.25"),
            reservaService.calcularIngresosTotales()
        );
        for (String ruta : java.util.List.of(
            "/",
            "/servicios",
            "/servicios/" + servicio.getId(),
            "/reservas",
            "/administracion"
        )) {
            mvc.perform(
                org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(ruta)
            ).andExpect(
                org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk()
            );
        }
    }

    @Test
    void inicioNoInsertaDatosDeDemostracion() {
        org.junit.jupiter.api.Assertions.assertEquals(0, servicioService.listarTodos().size());
        org.junit.jupiter.api.Assertions.assertEquals(0, reservaService.obtenerTotalReservas());
    }

    @Test
    void contextLoads() {}

    @Test
    @org.springframework.transaction.annotation.Transactional
    void consultasConDtoYCascadasEnDosPaginas() throws Exception {
        var categoriaA = new com.spacehub.model.Categoria(
            null,
            "Categoria A consulta",
            "bi-house",
            ""
        );
        var categoriaB = new com.spacehub.model.Categoria(
            null,
            "Categoria B consulta",
            "bi-house",
            ""
        );
        var vacia = new com.spacehub.model.Categoria(
            null,
            "Categoria sin espacios",
            "bi-house",
            ""
        );
        entityManager.persist(categoriaA);
        entityManager.persist(categoriaB);
        entityManager.persist(vacia);
        var a = crearEspacio("Espacio A consulta", categoriaA, 25, 5);
        var b = crearEspacio("Espacio B consulta", categoriaB, 30, 5);
        entityManager.persist(a);
        entityManager.persist(b);
        entityManager.flush();
        var fecha = java.time.LocalDate.now(java.time.ZoneId.of("America/Lima")).plusDays(3);
        reservaService.crearReserva(
            a.getId(),
            adminPruebas,
            fecha,
            java.time.LocalTime.of(10, 0),
            java.time.LocalTime.of(11, 30)
        );
        reservaService.crearReserva(
            b.getId(),
            adminPruebas,
            fecha,
            java.time.LocalTime.of(10, 0),
            java.time.LocalTime.of(11, 0)
        );
        entityManager.flush();
        entityManager.clear();
        var listado = reservaService.consultarListado(categoriaA.getId(), a.getId());
        org.junit.jupiter.api.Assertions.assertEquals(1, listado.size());
        var dto = listado.get(0);
        org.junit.jupiter.api.Assertions.assertEquals("Admin Prueba", dto.getClienteNombre());
        org.junit.jupiter.api.Assertions.assertEquals(
            "admin-test@example.com",
            dto.getClienteCorreo()
        );
        org.junit.jupiter.api.Assertions.assertEquals("Espacio A consulta", dto.getEspacioNombre());
        org.junit.jupiter.api.Assertions.assertEquals(
            "Categoria A consulta",
            dto.getCategoriaNombre()
        );
        org.junit.jupiter.api.Assertions.assertEquals(
            new java.math.BigDecimal("37.50"),
            dto.getTotal()
        );
        org.junit.jupiter.api.Assertions.assertEquals("1 h 30 min", dto.getDuracionTexto());
        org.junit.jupiter.api.Assertions.assertEquals(
            2,
            reservaService.consultarListado(null, null).size()
        );
        org.junit.jupiter.api.Assertions.assertTrue(
            reservaService.consultarListado(vacia.getId(), null).isEmpty()
        );
        for (String ruta : java.util.List.of("/servicios", "/admin/reservas")) {
            mvc.perform(
                org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(ruta)
            )
                .andExpect(
                    org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk()
                )
                .andExpect(
                    org.springframework.test.web.servlet.result.MockMvcResultMatchers.model().attribute(
                        "espaciosFiltro",
                        org.hamcrest.Matchers.empty()
                    )
                );
            mvc.perform(
                org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(ruta)
                    .param("categoriaId", categoriaA.getId().toString())
                    .param("espacioId", a.getId().toString())
            )
                .andExpect(
                    org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk()
                )
                .andExpect(
                    org.springframework.test.web.servlet.result.MockMvcResultMatchers.model().attribute(
                        "espaciosFiltro",
                        org.hamcrest.Matchers.hasSize(1)
                    )
                )
                .andExpect(
                    org.springframework.test.web.servlet.result.MockMvcResultMatchers.content().string(
                        org.hamcrest.Matchers.not(
                            org.hamcrest.Matchers.containsString("Espacio B consulta")
                        )
                    )
                );
            mvc.perform(
                org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(ruta).param(
                    "categoriaId",
                    vacia.getId().toString()
                )
            )
                .andExpect(
                    org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk()
                )
                .andExpect(
                    org.springframework.test.web.servlet.result.MockMvcResultMatchers.content().string(
                        org.hamcrest.Matchers.containsString("No hay espacios en esta categoría")
                    )
                );
            mvc.perform(
                org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(ruta)
                    .param("categoriaId", categoriaA.getId().toString())
                    .param("espacioId", b.getId().toString())
            ).andExpect(
                org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isBadRequest()
            );
            mvc.perform(
                org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(ruta).param(
                    "espacioId",
                    a.getId().toString()
                )
            ).andExpect(
                org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isBadRequest()
            );
            mvc.perform(
                org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(ruta).param(
                    "categoriaId",
                    "-1"
                )
            ).andExpect(
                org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isBadRequest()
            );
        }
        mvc.perform(
            org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(
                "/servicios"
            ).param("categoria", categoriaA.getNombre())
        )
            .andExpect(
                org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk()
            )
            .andExpect(
                org.springframework.test.web.servlet.result.MockMvcResultMatchers.model().attribute(
                    "categoriaId",
                    categoriaA.getId()
                )
            );
        var publico = sinSesion();
        publico
            .perform(
                org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(
                    "/servicios"
                ).param("categoriaId", categoriaA.getId().toString())
            )
            .andExpect(
                org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk()
            );
        publico
            .perform(
                org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(
                    "/admin/reservas"
                ).param("categoriaId", categoriaA.getId().toString())
            )
            .andExpect(
                org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl(
                    "/login"
                )
            );
    }

    @Test
    void paginasDeErrorYDetalleInexistenteRespondenSinExponerDetallesInternos() throws Exception {
        mvc.perform(
            org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/servicios/-1")
        ).andExpect(
            org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isNotFound()
        );
        for (int codigo : new int[] { 400, 404, 500 }) {
            mvc.perform(
                org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/error")
                    .accept(org.springframework.http.MediaType.TEXT_HTML)
                    .requestAttr(jakarta.servlet.RequestDispatcher.ERROR_STATUS_CODE, codigo)
            )
                .andExpect(
                    org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().is(
                        codigo
                    )
                )
                .andExpect(
                    org.springframework.test.web.servlet.result.MockMvcResultMatchers.content().string(
                        org.hamcrest.Matchers.containsString("Ver catálogo")
                    )
                );
        }
    }
}

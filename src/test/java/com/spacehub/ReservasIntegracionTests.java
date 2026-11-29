package com.spacehub;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

class ReservasIntegracionTests extends SpacehubTestBase {

    @Test
    @org.springframework.transaction.annotation.Transactional
    void reservasRechazanFraccionesYFechasFueraDeMySQLSinGuardar() throws Exception {
        var espacio = espacioParaRevision();
        var fecha = java.time.LocalDate.now(java.time.ZoneId.of("America/Lima")).plusDays(3);
        long antes = reservaService.obtenerTotalReservas();
        for (var inicio : java.util.List.of(
            java.time.LocalTime.of(10, 0, 30),
            java.time.LocalTime.of(10, 0, 0, 500000000)
        )) {
            org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class, () ->
                reservaService.crearReserva(
                    espacio.getId(),
                    adminPruebas,
                    fecha,
                    inicio,
                    inicio.plusHours(1)
                )
            );
            mvc.perform(
                org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(
                    "/reservas"
                )
                    .param("servicioId", espacio.getId().toString())
                    .param("fecha", fecha.toString())
                    .param("horaInicio", inicio.toString())
                    .param("horaFin", inicio.plusHours(1).toString())
            ).andExpect(
                org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash().attributeExists(
                    "error"
                )
            );
        }
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class, () ->
            reservaService.crearReserva(
                espacio.getId(),
                adminPruebas,
                java.time.LocalDate.of(10000, 1, 1),
                java.time.LocalTime.of(10, 0),
                java.time.LocalTime.of(11, 0)
            )
        );
        mvc.perform(
            org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/reservas")
                .param("servicioId", espacio.getId().toString())
                .param("fecha", "+10000-01-01")
                .param("horaInicio", "10:00")
                .param("horaFin", "11:00")
        ).andExpect(
            org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash().attributeExists(
                "error"
            )
        );
        org.junit.jupiter.api.Assertions.assertEquals(antes, reservaService.obtenerTotalReservas());
        var valida = reservaService.crearReserva(
            espacio.getId(),
            adminPruebas,
            fecha,
            java.time.LocalTime.of(10, 0),
            java.time.LocalTime.of(11, 30)
        );
        org.junit.jupiter.api.Assertions.assertEquals(
            new java.math.BigDecimal("68.25"),
            valida.getTotal()
        );
        var form = reservaService.formulario(valida.getId());
        form.setHoraFin(java.time.LocalTime.of(11, 30, 1));
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class, () ->
            reservaService.editar(form)
        );
        org.junit.jupiter.api.Assertions.assertEquals(
            java.time.LocalTime.of(11, 30),
            valida.getHoraFin()
        );
    }

    @Test
    @org.springframework.transaction.annotation.Transactional
    void reservaRechazaImporteFueraDelDecimalDeMySQL() {
        var c = new com.spacehub.model.Categoria(null, "Importes", "bi-house", "");
        entityManager.persist(c);
        var e = crearEspacio("Tarifa maxima", c, 99999999.99, 5);
        entityManager.flush();
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class, () ->
            reservaService.crearReserva(
                e.getId(),
                adminPruebas,
                java.time.LocalDate.now(java.time.ZoneId.of("America/Lima")).plusDays(2),
                java.time.LocalTime.of(10, 0),
                java.time.LocalTime.of(12, 0)
            )
        );
        org.junit.jupiter.api.Assertions.assertEquals(0, reservaService.obtenerTotalReservas());
    }

    @Test
    @org.springframework.transaction.annotation.Transactional
    void crudReservasCrucesEstadosImportesYFechas() throws Exception {
        var categoria = new com.spacehub.model.Categoria(null, "Reservas CRUD", "bi-house", "");
        entityManager.persist(categoria);
        var espacio = crearEspacio("Reserva CRUD", categoria, 45.50, 5);
        entityManager.flush();
        var fecha = java.time.LocalDate.now(java.time.ZoneId.of("America/Lima")).plusDays(5);
        var r = reservaService.crearReserva(
            espacio.getId(),
            adminPruebas,
            fecha,
            java.time.LocalTime.of(10, 0),
            java.time.LocalTime.of(11, 30)
        );
        org.junit.jupiter.api.Assertions.assertEquals(
            new java.math.BigDecimal("68.25"),
            r.getTotal()
        );
        org.junit.jupiter.api.Assertions.assertEquals("1 h 30 min", r.getDuracionTexto());
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class, () ->
            reservaService.crearReserva(
                espacio.getId(),
                adminPruebas,
                fecha,
                java.time.LocalTime.of(11, 0),
                java.time.LocalTime.of(12, 0)
            )
        );
        var consecutiva = reservaService.crearReserva(
            espacio.getId(),
            adminPruebas,
            fecha,
            java.time.LocalTime.of(11, 30),
            java.time.LocalTime.of(12, 30)
        );
        for (String ruta : java.util.List.of(
            "/admin/reservas",
            "/admin/reservas/editar/" + r.getId()
        ))
            mvc.perform(
                org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(ruta)
            ).andExpect(
                org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk()
            );
        mvc.perform(
            org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(
                "/admin/reservas/estado/" + r.getId()
            ).param("estado", "Aprobada")
        ).andExpect(
            org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash().attributeExists(
                "mensaje"
            )
        );
        org.junit.jupiter.api.Assertions.assertEquals("Aprobada", r.getEstado());
        espacio.setPrecioPorHora(new java.math.BigDecimal("50.00"));
        entityManager.flush();
        reservaService.cambiarEstado(r.getId(), "Rechazada");
        org.junit.jupiter.api.Assertions.assertEquals(
            new java.math.BigDecimal("68.25"),
            r.getTotal()
        );
        var reemplazo = reservaService.crearReserva(
            espacio.getId(),
            adminPruebas,
            fecha,
            java.time.LocalTime.of(10, 0),
            java.time.LocalTime.of(11, 30)
        );
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class, () ->
            reservaService.cambiarEstado(r.getId(), "Aprobada")
        );
        mvc.perform(
            org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(
                "/admin/reservas/guardar"
            )
                .param("id", r.getId().toString())
                .param("fecha", fecha.toString())
                .param("horaInicio", "13:00")
                .param("horaFin", "14:30")
                .param("estado", "Pendiente")
        ).andExpect(
            org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl(
                "/admin/reservas"
            )
        );
        org.junit.jupiter.api.Assertions.assertEquals(
            new java.math.BigDecimal("75.00"),
            r.getTotal()
        );
        mvc.perform(
            org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(
                "/admin/reservas/guardar"
            )
                .param("id", r.getId().toString())
                .param("fecha", fecha.toString())
                .param("horaInicio", "15:00")
                .param("horaFin", "14:00")
                .param("estado", "Inventado")
        ).andExpect(
            org.springframework.test.web.servlet.result.MockMvcResultMatchers.model().attributeHasFieldErrors(
                "reservaForm",
                "horarioValido",
                "estado"
            )
        );
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class, () ->
            reservaService.crearReserva(
                espacio.getId(),
                adminPruebas,
                fecha.minusDays(10),
                java.time.LocalTime.of(9, 0),
                java.time.LocalTime.of(10, 0)
            )
        );
        mvc.perform(
            org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(
                "/admin/reservas/eliminar/" + r.getId()
            )
        ).andExpect(
            org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isMethodNotAllowed()
        );
        mvc.perform(
            org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(
                "/admin/reservas/eliminar/" + r.getId()
            )
        ).andExpect(
            org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash().attributeExists(
                "mensaje"
            )
        );
        entityManager.clear();
        org.junit.jupiter.api.Assertions.assertNull(
            entityManager.find(com.spacehub.model.Reserva.class, r.getId())
        );
        mvc.perform(
            org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(
                "/admin/reservas/editar/" + r.getId()
            )
        ).andExpect(
            org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isNotFound()
        );
    }

    @Test
    void solicitudesSimultaneasNoDuplicanHorario() throws Exception {
        Long[] ids = transacciones.execute(status -> {
            var c = new com.spacehub.model.Categoria(null, "Concurrencia", "bi-house", "");
            entityManager.persist(c);
            var e = crearEspacio("Simultaneas", c, 20, 5);
            entityManager.flush();
            return new Long[] { c.getId(), e.getId() };
        });
        var ejecutor = java.util.concurrent.Executors.newFixedThreadPool(2);
        try {
            var salida = new java.util.concurrent.CountDownLatch(1);
            java.util.concurrent.Callable<Boolean> intento = () -> {
                salida.await();
                try {
                    reservaService.crearReserva(
                        ids[1],
                        adminPruebas,
                        java.time.LocalDate.now(java.time.ZoneId.of("America/Lima")).plusDays(10),
                        java.time.LocalTime.of(10, 0),
                        java.time.LocalTime.of(11, 0)
                    );
                    return true;
                } catch (IllegalArgumentException ex) {
                    return false;
                }
            };
            var uno = ejecutor.submit(intento);
            var dos = ejecutor.submit(intento);
            salida.countDown();
            org.junit.jupiter.api.Assertions.assertNotEquals(
                uno.get(15, java.util.concurrent.TimeUnit.SECONDS),
                dos.get(15, java.util.concurrent.TimeUnit.SECONDS)
            );
        } finally {
            ejecutor.shutdownNow();
            ejecutor.awaitTermination(15, java.util.concurrent.TimeUnit.SECONDS);
            transacciones.executeWithoutResult(status -> {
                entityManager
                    .createQuery("delete from Reserva r where r.servicio.id=:id")
                    .setParameter("id", ids[1])
                    .executeUpdate();
                entityManager.remove(entityManager.find(com.spacehub.model.Servicio.class, ids[1]));
                entityManager.flush();
                entityManager.remove(
                    entityManager.find(com.spacehub.model.Categoria.class, ids[0])
                );
            });
        }
    }

    @Test
    @org.springframework.transaction.annotation.Transactional
    void crudEspaciosConFotosComodidadesYReservas() throws Exception {
        var categoria = new com.spacehub.model.Categoria(
            null,
            "Espacios CRUD",
            "bi-house",
            "Prueba"
        );
        entityManager.persist(categoria);
        entityManager.flush();
        var alta = org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(
            "/admin/servicios/guardar"
        )
            .param("nombre", "Nuevo espacio CRUD")
            .param("categoriaId", categoria.getId().toString())
            .param("distrito", "Lima")
            .param("direccion", "Av. Prueba 123")
            .param("precioPorHora", "35.50")
            .param("capacidad", "12")
            .param("estado", "Disponible")
            .param("imagenes", "https://example.com/foto.jpg")
            .param("comodidades", "bi-wifi|WiFi\nbi-cup-hot|Cafe");
        mvc.perform(alta).andExpect(
            org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl(
                "/admin/servicios"
            )
        );
        entityManager.clear();
        var espacio = entityManager
            .createQuery(
                "select s from Servicio s where s.nombre = 'Nuevo espacio CRUD'",
                com.spacehub.model.Servicio.class
            )
            .getSingleResult();
        Long id = espacio.getId();
        org.junit.jupiter.api.Assertions.assertEquals(2, espacio.getServicios().size());
        org.junit.jupiter.api.Assertions.assertEquals(
            "https://example.com/foto.jpg",
            espacio.getImagenes().get(0)
        );
        for (String ruta : java.util.List.of(
            "/admin/servicios",
            "/admin/servicios/nuevo",
            "/admin/servicios/editar/" + id,
            "/servicios/" + id
        )) {
            mvc.perform(
                org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(ruta)
            ).andExpect(
                org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk()
            );
        }
        mvc.perform(
            org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(
                "/admin/servicios/guardar"
            )
                .param("nombre", "x")
                .param("precioPorHora", "0")
                .param("capacidad", "1001")
                .param("imagenes", "javascript:alert(1)")
                .param("comodidades", "sin separador")
        ).andExpect(
            org.springframework.test.web.servlet.result.MockMvcResultMatchers.model().attributeHasFieldErrors(
                "servicioForm",
                "nombre",
                "categoriaId",
                "precioPorHora",
                "capacidad",
                "imagenesValidas",
                "comodidadesValidas"
            )
        );
        mvc.perform(
            org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(
                "/admin/servicios/guardar"
            )
                .param("id", id.toString())
                .param("version", "0")
                .param("nombre", "Espacio editado")
                .param("categoriaId", categoria.getId().toString())
                .param("distrito", "Surco")
                .param("direccion", "Av. Prueba 456")
                .param("precioPorHora", "40.25")
                .param("capacidad", "15")
                .param("estado", "Ocupado")
                .param("imagenes", "https://example.com/nueva.jpg")
                .param("comodidades", "bi-snow|Aire acondicionado")
        ).andExpect(
            org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl(
                "/admin/servicios"
            )
        );
        entityManager.clear();
        espacio = entityManager.find(com.spacehub.model.Servicio.class, id);
        org.junit.jupiter.api.Assertions.assertEquals("Espacio editado", espacio.getNombre());
        org.junit.jupiter.api.Assertions.assertEquals(1, espacio.getServicios().size());
        org.junit.jupiter.api.Assertions.assertEquals(
            "https://example.com/nueva.jpg",
            espacio.getImagenes().get(0)
        );
        var sinFotos = servicioService.formulario(id);
        sinFotos.setImagenes("");
        sinFotos.setComodidades("");
        servicioService.guardar(sinFotos);
        entityManager.clear();
        espacio = entityManager.find(com.spacehub.model.Servicio.class, id);
        org.junit.jupiter.api.Assertions.assertTrue(espacio.getImagenes().isEmpty());
        org.junit.jupiter.api.Assertions.assertTrue(espacio.getServicios().isEmpty());
        for (String ruta : java.util.List.of("/", "/servicios", "/servicios/" + id)) {
            mvc.perform(
                org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(ruta)
            )
                .andExpect(
                    org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk()
                )
                .andExpect(
                    org.springframework.test.web.servlet.result.MockMvcResultMatchers.content().string(
                        org.hamcrest.Matchers.containsString("Sin fotos disponibles")
                    )
                );
        }
        var rol = new com.spacehub.model.Rol(null, "CLIENTE_CRUD");
        entityManager.persist(rol);
        var usuario = new com.spacehub.model.Usuario(
            null,
            "Cliente",
            "Prueba",
            "crud@example.com",
            "999000000",
            "demo12345",
            rol
        );
        entityManager.persist(usuario);
        var reserva = new com.spacehub.model.Reserva(
            espacio,
            usuario,
            java.time.LocalDate.now(java.time.ZoneId.of("America/Lima")).plusDays(30),
            java.time.LocalTime.of(10, 0),
            java.time.LocalTime.of(11, 0),
            new java.math.BigDecimal("40.25")
        );
        entityManager.persist(reserva);
        entityManager.flush();
        mvc.perform(
            org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(
                "/admin/servicios/eliminar/" + id
            )
        ).andExpect(
            org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash().attributeExists(
                "error"
            )
        );
        org.junit.jupiter.api.Assertions.assertNotNull(
            entityManager.find(com.spacehub.model.Servicio.class, id)
        );
        entityManager.remove(reserva);
        entityManager.flush();
        mvc.perform(
            org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(
                "/admin/servicios/eliminar/" + id
            )
        ).andExpect(
            org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isMethodNotAllowed()
        );
        mvc.perform(
            org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(
                "/admin/servicios/eliminar/" + id
            )
        ).andExpect(
            org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash().attributeExists(
                "mensaje"
            )
        );
        entityManager.clear();
        org.junit.jupiter.api.Assertions.assertNull(
            entityManager.find(com.spacehub.model.Servicio.class, id)
        );
        org.junit.jupiter.api.Assertions.assertEquals(
            0L,
            entityManager
                .createQuery(
                    "select count(i) from ServicioImagen i where i.servicio.id = :id",
                    Long.class
                )
                .setParameter("id", id)
                .getSingleResult()
        );
        org.junit.jupiter.api.Assertions.assertEquals(
            0L,
            entityManager
                .createQuery(
                    "select count(i) from ServicioIncluido i where i.servicio.id = :id",
                    Long.class
                )
                .setParameter("id", id)
                .getSingleResult()
        );
        mvc.perform(
            org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(
                "/admin/servicios/editar/" + id
            )
        ).andExpect(
            org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isNotFound()
        );
    }

    @Test
    @org.springframework.transaction.annotation.Transactional
    void persisteRelacionesImagenesEImportes() {
        var rol = new com.spacehub.model.Rol(null, "CLIENTE_TEST");
        entityManager.persist(rol);
        var usuario = new com.spacehub.model.Usuario(
            null,
            "Cliente",
            "Prueba",
            "prueba@example.com",
            "999000000",
            "password-demo",
            rol
        );
        entityManager.persist(usuario);
        var categoria = new com.spacehub.model.Categoria(
            null,
            "Prueba",
            "bi-house",
            "Categoria de prueba"
        );
        entityManager.persist(categoria);
        var servicio = new com.spacehub.model.Servicio(
            null,
            "Espacio de prueba",
            categoria,
            "Lima",
            "Direccion de prueba",
            "",
            45.50,
            10,
            "Disponible",
            "Prueba",
            "Detalle",
            new java.util.ArrayList<>(
                java.util.List.of(new com.spacehub.model.ServicioIncluido("bi-wifi", "WiFi"))
            ),
            null
        );
        var imagen = new com.spacehub.model.ServicioImagen();
        imagen.setUrl("https://example.com/espacio.jpg");
        servicio.setImagenesPersistidas(java.util.List.of(imagen));
        entityManager.persist(servicio);
        var reserva = new com.spacehub.model.Reserva(
            servicio,
            usuario,
            java.time.LocalDate.now(java.time.ZoneId.of("America/Lima")).plusDays(30),
            java.time.LocalTime.of(10, 0),
            java.time.LocalTime.of(12, 0),
            new java.math.BigDecimal("91.00")
        );
        entityManager.persist(reserva);
        entityManager.flush();
        entityManager.clear();
        var guardada = entityManager.find(com.spacehub.model.Reserva.class, reserva.getId());
        org.junit.jupiter.api.Assertions.assertEquals(
            "prueba@example.com",
            guardada.getClienteCorreo()
        );
        org.junit.jupiter.api.Assertions.assertEquals(
            "Cliente Prueba",
            guardada.getClienteNombre()
        );
        org.junit.jupiter.api.Assertions.assertEquals(
            "Prueba",
            guardada.getServicio().getCategoria().getNombre()
        );
        org.junit.jupiter.api.Assertions.assertEquals(
            new java.math.BigDecimal("91.00"),
            guardada.getTotal()
        );
        org.junit.jupiter.api.Assertions.assertEquals(
            new java.math.BigDecimal("45.50"),
            guardada.getServicio().getPrecioPorHora()
        );
        org.junit.jupiter.api.Assertions.assertEquals(
            "WiFi",
            guardada.getServicio().getServicios().get(0).getTexto()
        );
        org.junit.jupiter.api.Assertions.assertEquals(
            "https://example.com/espacio.jpg",
            guardada.getServicio().getImagenes().get(0)
        );
    }

    @Test
    @org.springframework.transaction.annotation.Transactional
    void reservaExigeUnaHoraEnServicioYFormulario() throws Exception {
        var espacio = espacioParaRevision();
        var fecha = java.time.LocalDate.now(java.time.ZoneId.of("America/Lima")).plusDays(2);
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class, () ->
            reservaService.crearReserva(
                espacio.getId(),
                adminPruebas,
                fecha,
                java.time.LocalTime.of(10, 0),
                java.time.LocalTime.of(10, 59)
            )
        );
        mvc.perform(
            org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/reservas")
                .param("servicioId", espacio.getId().toString())
                .param("fecha", fecha.toString())
                .param("horaInicio", "10:00")
                .param("horaFin", "10:59")
        ).andExpect(
            org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash().attributeExists(
                "error"
            )
        );
        org.junit.jupiter.api.Assertions.assertEquals(0, reservaService.obtenerTotalReservas());
        var reserva = reservaService.crearReserva(
            espacio.getId(),
            adminPruebas,
            fecha,
            java.time.LocalTime.of(10, 0),
            java.time.LocalTime.of(11, 0)
        );
        org.junit.jupiter.api.Assertions.assertEquals(
            new java.math.BigDecimal("45.50"),
            reserva.getTotal()
        );
        mvc.perform(
            org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(
                "/admin/reservas/guardar"
            )
                .param("id", reserva.getId().toString())
                .param("fecha", fecha.toString())
                .param("horaInicio", "10:00")
                .param("horaFin", "10:30")
                .param("estado", "Pendiente")
        ).andExpect(
            org.springframework.test.web.servlet.result.MockMvcResultMatchers.model().attributeHasFieldErrors(
                "reservaForm",
                "duracionValida"
            )
        );
    }

    @Test
    @org.springframework.transaction.annotation.Transactional
    void noApruebaNiReactivaReservasPasadasODeEspaciosOcupados() throws Exception {
        var espacio = espacioParaRevision();
        var fecha = java.time.LocalDate.now(java.time.ZoneId.of("America/Lima")).plusDays(2);
        var reserva = reservaService.crearReserva(
            espacio.getId(),
            adminPruebas,
            fecha,
            java.time.LocalTime.of(10, 0),
            java.time.LocalTime.of(11, 0)
        );
        reservaService.cambiarEstado(reserva.getId(), "Rechazada");
        espacio.setEstado("Ocupado");
        entityManager.flush();
        mvc.perform(
            org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(
                "/admin/reservas/estado/" + reserva.getId()
            ).param("estado", "Aprobada")
        ).andExpect(
            org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash().attributeExists(
                "error"
            )
        );
        var form = reservaService.formulario(reserva.getId());
        form.setEstado("Pendiente");
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class, () ->
            reservaService.editar(form)
        );
        org.junit.jupiter.api.Assertions.assertEquals("Rechazada", reserva.getEstado());
        espacio.setEstado("Disponible");
        reserva.setFecha(fecha.minusDays(4));
        entityManager.flush();
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class, () ->
            reservaService.cambiarEstado(reserva.getId(), "Aprobada")
        );
        form.setFecha(reserva.getFecha());
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class, () ->
            reservaService.editar(form)
        );
        org.junit.jupiter.api.Assertions.assertEquals("Rechazada", reserva.getEstado());
        reservaService.cambiarEstado(reserva.getId(), "Rechazada");
    }
}

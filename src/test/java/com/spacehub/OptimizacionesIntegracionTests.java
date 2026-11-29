package com.spacehub;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import org.junit.jupiter.api.Test;
import org.springframework.transaction.annotation.Transactional;

class OptimizacionesIntegracionTests extends SpacehubTestBase {

    @Test
    @Transactional
    void busquedaConsultaTodoElCatalogoYConservaFiltros() throws Exception {
        var categoria = new com.spacehub.model.Categoria(null, "Busqueda", "bi-house", "");
        entityManager.persist(categoria);
        for (int i = 0; i < 22; i++) crearEspacio("Sala especial " + i, categoria, 25, 10);
        crearEspacio("Otro local", categoria, 25, 10);
        entityManager.flush();
        mvc.perform(
            get("/servicios")
                .param("categoriaId", categoria.getId().toString())
                .param("q", "especial")
        )
            .andExpect(status().isOk())
            .andExpect(model().attribute("servicios", org.hamcrest.Matchers.hasSize(20)))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("q=especial")));
        mvc.perform(
            get("/servicios")
                .param("categoriaId", categoria.getId().toString())
                .param("q", "especial")
                .param("pagina", "1")
        ).andExpect(model().attribute("servicios", org.hamcrest.Matchers.hasSize(2)));
        mvc.perform(get("/servicios").param("q", "%")).andExpect(
            model().attribute("servicios", org.hamcrest.Matchers.hasSize(0))
        );
    }

    @Test
    @Transactional
    void apiPaginaEspaciosYReservasSinMezclarUsuarios() throws Exception {
        var espacio = espacioParaRevision();
        for (int i = 0; i < 23; i++) crearEspacio("API " + i, espacio.getCategoria(), 25, 10);
        for (int i = 0; i < 21; i++) {
            entityManager.persist(
                new com.spacehub.model.Reserva(
                    espacio,
                    entityManager.find(com.spacehub.model.Usuario.class, adminPruebas),
                    java.time.LocalDate.now().plusDays(i + 2),
                    java.time.LocalTime.of(10, 0),
                    java.time.LocalTime.of(11, 0),
                    java.math.BigDecimal.TEN
                )
            );
        }
        entityManager.flush();
        var cliente = sinSesion();
        String token = "Bearer " + tokenPara(adminPruebas);
        cliente
            .perform(
                get("/api/v1/espacios")
                    .header("Authorization", token)
                    .param("pagina", "1")
                    .param("tamano", "20")
            )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.contenido.length()").value(4))
            .andExpect(jsonPath("$.totalElementos").value(24));
        cliente
            .perform(get("/api/v1/reservas").header("Authorization", token).param("pagina", "1"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.contenido.length()").value(1))
            .andExpect(jsonPath("$.totalElementos").value(21));
        cliente
            .perform(
                get("/api/v1/espacios").header("Authorization", token).param("tamano", "10000")
            )
            .andExpect(jsonPath("$.tamano").value(100));
    }

    @Test
    @Transactional
    void editarNombreConservaIdsDeImagenesYComodidades() {
        var espacio = espacioParaRevision();
        var formulario = servicioService.formulario(espacio.getId());
        formulario.setImagenes("https://example.com/foto.jpg");
        formulario.setComodidades("bi-wifi|WiFi");
        servicioService.guardar(formulario);
        Long imagen = entityManager
            .createQuery("select i.id from ServicioImagen i where i.servicio.id=:id", Long.class)
            .setParameter("id", espacio.getId())
            .getSingleResult();
        Long comodidad = espacio.getServicios().get(0).getId();
        formulario = servicioService.formulario(espacio.getId());
        formulario.setNombre("Nombre actualizado");
        servicioService.guardar(formulario);
        assertEquals(
            imagen,
            entityManager
                .createQuery(
                    "select i.id from ServicioImagen i where i.servicio.id=:id",
                    Long.class
                )
                .setParameter("id", espacio.getId())
                .getSingleResult()
        );
        assertEquals(comodidad, espacio.getServicios().get(0).getId());
    }
}

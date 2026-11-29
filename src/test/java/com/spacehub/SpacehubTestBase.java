package com.spacehub;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(
    properties = {
        "spring.datasource.url=jdbc:h2:mem:spacehub;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
    }
)
@org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc
abstract class SpacehubTestBase {

    @org.springframework.beans.factory.annotation.Autowired
    protected com.spacehub.service.TokenService tokens;

    @org.springframework.beans.factory.annotation.Autowired
    protected com.spacehub.service.AdminUsuarioService adminUsuarios;

    @org.springframework.beans.factory.annotation.Autowired
    protected com.spacehub.repository.UsuarioRepository repoUsuarios;

    @org.springframework.beans.factory.annotation.Autowired
    protected org.springframework.security.oauth2.jwt.JwtEncoder jwtEncoder;

    @org.springframework.beans.factory.annotation.Autowired
    protected com.fasterxml.jackson.databind.ObjectMapper json;

    protected String tokenPara(Long id) {
        return tokens.emitir(repoUsuarios.findOneById(id).orElseThrow()).access_token();
    }

    protected org.springframework.test.web.servlet.MockMvc sinSesion() {
        return org.springframework.test.web.servlet.setup.MockMvcBuilders.webAppContextSetup(
            webContext
        )
            .apply(
                org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity()
            )
            .build();
    }

    @org.springframework.beans.factory.annotation.Autowired
    protected com.spacehub.repository.MensajeContactoRepository mensajesContacto;

    @org.springframework.beans.factory.annotation.Autowired
    protected com.spacehub.service.ServicioService servicioService;

    @org.springframework.beans.factory.annotation.Autowired
    protected com.spacehub.service.UsuarioService usuarioService;

    @org.springframework.beans.factory.annotation.Autowired
    protected com.spacehub.service.ReservaService reservaService;

    @org.springframework.beans.factory.annotation.Autowired
    protected org.springframework.test.web.servlet.MockMvc mvc;

    @org.springframework.beans.factory.annotation.Autowired
    protected org.springframework.web.context.WebApplicationContext webContext;

    @org.springframework.beans.factory.annotation.Autowired
    protected org.springframework.transaction.support.TransactionTemplate transacciones;

    protected Long adminPruebas;

    @org.junit.jupiter.api.BeforeEach
    void prepararSesionAdmin() {
        adminPruebas = transacciones.execute(status -> {
            var rol = new com.spacehub.model.Rol(null, "ADMIN");
            entityManager.persist(rol);
            var usuario = new com.spacehub.model.Usuario(
                null,
                "Admin",
                "Prueba",
                "admin-test@example.com",
                "999000000",
                "clave-demo",
                rol
            );
            entityManager.persist(usuario);
            entityManager.flush();
            return usuario.getId();
        });
        var sesion = new org.springframework.mock.web.MockHttpSession();
        sesion.setAttribute("usuarioId", adminPruebas);
        sesion.setAttribute("versionSesion", 0L);
        sesion.setAttribute("csrf", "token-prueba");
        mvc = org.springframework.test.web.servlet.setup.MockMvcBuilders.webAppContextSetup(
            webContext
        )
            .apply(
                org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity()
            )
            .defaultRequest(
                org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/")
                    .session(sesion)
                    .param("_csrf", "token-prueba")
            )
            .build();
    }

    @org.junit.jupiter.api.AfterEach
    void limpiarAdmin() {
        transacciones.executeWithoutResult(status -> {
            var admin = entityManager.find(com.spacehub.model.Usuario.class, adminPruebas);
            if (admin != null) {
                entityManager
                    .createQuery("delete from Reserva r where r.usuario.id=:id")
                    .setParameter("id", adminPruebas)
                    .executeUpdate();
                var rol = admin.getRol();
                entityManager.remove(admin);
                entityManager.flush();
                entityManager.remove(rol);
            }
        });
    }

    @org.springframework.beans.factory.annotation.Autowired
    protected jakarta.persistence.EntityManager entityManager;

    protected com.spacehub.model.Servicio crearEspacio(
        String nombre,
        com.spacehub.model.Categoria categoria,
        double precio,
        int capacidad
    ) {
        var espacio = new com.spacehub.model.Servicio(
            null,
            nombre,
            categoria,
            "Lima",
            "Direccion",
            "",
            precio,
            capacidad,
            "Disponible",
            "",
            "",
            new java.util.ArrayList<>(),
            null
        );
        entityManager.persist(espacio);
        return espacio;
    }

    protected com.spacehub.model.Servicio espacioParaRevision() {
        var categoria = new com.spacehub.model.Categoria(
            null,
            "Revision de reservas",
            "bi-house",
            ""
        );
        entityManager.persist(categoria);
        var espacio = crearEspacio("Espacio de revision", categoria, 45.50, 10);
        entityManager.flush();
        return espacio;
    }

    @org.springframework.beans.factory.annotation.Autowired
    protected com.spacehub.controller.CategoriaController categoriaController;

    @org.springframework.beans.factory.annotation.Autowired
    protected com.spacehub.controller.PropietarioController propietarioController;
}

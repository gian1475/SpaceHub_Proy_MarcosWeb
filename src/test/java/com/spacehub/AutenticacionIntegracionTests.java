package com.spacehub;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

class AutenticacionIntegracionTests extends SpacehubTestBase {

    @Test
    @org.springframework.transaction.annotation.Transactional
    void reactivarCuentaNoRestauraSesionWebAnterior() throws Exception {
        var rol = new com.spacehub.model.Rol(null, "CLIENTE");
        entityManager.persist(rol);
        var usuario = new com.spacehub.model.Usuario(
            null,
            "Sesion",
            "Revocada",
            "sesion-revocada@example.com",
            "999000000",
            "cliente123",
            rol
        );
        entityManager.persist(usuario);
        entityManager.flush();
        var libre = sinSesion();
        var pagina = libre.perform(get("/login")).andReturn();
        var inicial = (org.springframework.mock.web.MockHttpSession) pagina
            .getRequest()
            .getSession();
        var acceso = libre
            .perform(
                post("/login")
                    .session(inicial)
                    .param("_csrf", (String) inicial.getAttribute("csrf"))
                    .param("correo", usuario.getCorreo())
                    .param("password", "cliente123")
            )
            .andExpect(redirectedUrl("/"))
            .andReturn();
        var conectada = (org.springframework.mock.web.MockHttpSession) acceso
            .getRequest()
            .getSession();
        libre.perform(get("/reservas").session(conectada)).andExpect(status().isOk());
        // Desactivar y reactivar antes de que el navegador vuelva a enviar una petición.
        adminUsuarios.actualizar(usuario.getId(), "CLIENTE", false, adminPruebas);
        adminUsuarios.actualizar(usuario.getId(), "CLIENTE", true, adminPruebas);
        libre.perform(get("/reservas").session(conectada)).andExpect(redirectedUrl("/login"));
        assertNull(conectada.getAttribute("usuarioId"));
    }

    @Test
    @org.springframework.transaction.annotation.Transactional
    void apiSiempreDevuelveJsonYRechazaClaimsInvalidos() throws Exception {
        var libre = sinSesion();
        String valido = tokenPara(adminPruebas);
        for (Object version : java.util.List.of("incorrecta", 0.5)) {
            var claims = org.springframework.security.oauth2.jwt.JwtClaimsSet.builder()
                .issuer("spacehub")
                .subject(adminPruebas.toString())
                .issuedAt(java.time.Instant.now())
                .expiresAt(java.time.Instant.now().plusSeconds(3600))
                .claim("version", version)
                .build();
            String token = jwtEncoder
                .encode(
                    org.springframework.security.oauth2.jwt.JwtEncoderParameters.from(
                        org.springframework.security.oauth2.jwt.JwsHeader.with(
                            org.springframework.security.oauth2.jose.jws.MacAlgorithm.HS256
                        ).build(),
                        claims
                    )
                )
                .getTokenValue();
            libre
                .perform(get("/api/servicios").header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith("application/json"))
                .andExpect(jsonPath("$.mensaje").isNotEmpty());
        }
        var claims = org.springframework.security.oauth2.jwt.JwtClaimsSet.builder()
            .issuer("spacehub")
            .subject(adminPruebas.toString())
            .claim("version", 0)
            .build();
        String sinVencimiento = jwtEncoder
            .encode(
                org.springframework.security.oauth2.jwt.JwtEncoderParameters.from(
                    org.springframework.security.oauth2.jwt.JwsHeader.with(
                        org.springframework.security.oauth2.jose.jws.MacAlgorithm.HS256
                    ).build(),
                    claims
                )
            )
            .getTokenValue();
        libre
            .perform(get("/api/servicios").header("Authorization", "Bearer " + sinVencimiento))
            .andExpect(status().isUnauthorized());
        libre
            .perform(get("/api/servicios").header("Authorization", "Bearer alterado"))
            .andExpect(status().isUnauthorized())
            .andExpect(content().contentTypeCompatibleWith("application/json"));
        libre
            .perform(
                get("/api/v1/espacios/-1")
                    .header("Authorization", "Bearer " + valido)
                    .accept("text/html")
            )
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.mensaje").isNotEmpty());
        libre
            .perform(
                post("/api/reservas")
                    .header("Authorization", "Bearer " + valido)
                    .contentType("application/json")
                    .content("{no-es-json")
            )
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.mensaje").isNotEmpty());
    }

    @Test
    @org.springframework.transaction.annotation.Transactional
    void jwtExigeFirmaVigenciaYAislaReservasPorUsuario() throws Exception {
        var libre = sinSesion();
        var espacio = espacioParaRevision();
        var rol = new com.spacehub.model.Rol(null, "CLIENTE");
        entityManager.persist(rol);
        var cliente = new com.spacehub.model.Usuario(
            null,
            "Cliente",
            "JWT",
            "jwt@example.com",
            "999000000",
            "cliente123",
            rol
        );
        entityManager.persist(cliente);
        entityManager.flush();
        // Incluso una sesión web de administrador no sustituye al JWT.
        mvc.perform(get("/api/v1/espacios")).andExpect(status().isUnauthorized());
        libre
            .perform(
                post("/api/auth/login")
                    .contentType("application/json")
                    .content("{\"correo\":\"jwt@example.com\",\"password\":\"incorrecta\"}")
            )
            .andExpect(status().isUnauthorized());
        var login = libre
            .perform(
                post("/api/auth/login")
                    .contentType("application/json")
                    .content("{\"correo\":\"jwt@example.com\",\"password\":\"cliente123\"}")
            )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.token_type").value("Bearer"))
            .andExpect(cookie().doesNotExist("JSESSIONID"))
            .andReturn();
        String token = json
            .readTree(login.getResponse().getContentAsString())
            .get("access_token")
            .asText();
        libre
            .perform(get("/api/servicios").header("Authorization", "Bearer " + token))
            .andExpect(status().isOk());
        libre
            .perform(get("/api/reservas").header("Authorization", "Bearer inventado"))
            .andExpect(status().isUnauthorized());
        var partes = token.split("\\.");
        partes[2] = (partes[2].startsWith("A") ? "B" : "A") + partes[2].substring(1);
        libre
            .perform(
                get("/api/reservas").header("Authorization", "Bearer " + String.join(".", partes))
            )
            .andExpect(status().isUnauthorized());
        var claims = org.springframework.security.oauth2.jwt.JwtClaimsSet.builder()
            .issuer("spacehub")
            .subject(cliente.getId().toString())
            .issuedAt(java.time.Instant.now().minusSeconds(7200))
            .expiresAt(java.time.Instant.now().minusSeconds(3600))
            .claim("version", 0)
            .build();
        String vencido = jwtEncoder
            .encode(
                org.springframework.security.oauth2.jwt.JwtEncoderParameters.from(
                    org.springframework.security.oauth2.jwt.JwsHeader.with(
                        org.springframework.security.oauth2.jose.jws.MacAlgorithm.HS256
                    ).build(),
                    claims
                )
            )
            .getTokenValue();
        libre
            .perform(get("/api/reservas").header("Authorization", "Bearer " + vencido))
            .andExpect(status().isUnauthorized());
        var fecha = java.time.LocalDate.now(java.time.ZoneId.of("America/Lima")).plusDays(6);
        reservaService.crearReserva(
            espacio.getId(),
            adminPruebas,
            fecha,
            java.time.LocalTime.of(8, 0),
            java.time.LocalTime.of(9, 0)
        );
        String entrada =
            "{\"servicioId\":" +
            espacio.getId() +
            ",\"fecha\":\"" +
            fecha +
            "\",\"horaInicio\":\"10:00\",\"horaFin\":\"11:30\",\"usuarioId\":" +
            adminPruebas +
            ",\"estado\":\"Aprobada\"}";
        libre
            .perform(
                post("/api/reservas")
                    .header("Authorization", "Bearer " + token)
                    .contentType("application/json")
                    .content(entrada)
            )
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.total").value(68.25))
            .andExpect(jsonPath("$.estado").value("Pendiente"));
        libre
            .perform(get("/api/reservas").header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.contenido", org.hamcrest.Matchers.hasSize(1)));
        libre
            .perform(
                post("/api/reservas")
                    .header("Authorization", "Bearer " + token)
                    .contentType("application/json")
                    .content(entrada)
            )
            .andExpect(status().isBadRequest());
        libre
            .perform(
                post("/api/reservas")
                    .header("Authorization", "Bearer " + token)
                    .contentType("application/json")
                    .content("{}")
            )
            .andExpect(status().isBadRequest());
        libre
            .perform(get("/api/admin/prueba").header("Authorization", "Bearer " + token))
            .andExpect(status().isForbidden());
    }

    @Test
    @org.springframework.transaction.annotation.Transactional
    void adminGestionaUsuariosRevocaTokensYProtegeSuCuenta() throws Exception {
        var rol = new com.spacehub.model.Rol(null, "CLIENTE");
        entityManager.persist(rol);
        var propietario = new com.spacehub.model.Rol(null, "PROPIETARIO");
        entityManager.persist(propietario);
        var cliente = new com.spacehub.model.Usuario(
            null,
            "Gestion",
            "Prueba",
            "gestion@example.com",
            "999000000",
            "cliente123",
            rol
        );
        entityManager.persist(cliente);
        entityManager.flush();
        String viejo = tokenPara(cliente.getId());
        var libre = sinSesion();
        mvc.perform(get("/admin/usuarios"))
            .andExpect(status().isOk())
            .andExpect(
                content().string(org.hamcrest.Matchers.containsString("gestion@example.com"))
            );
        mvc.perform(
            post("/admin/usuarios/{id}/guardar", adminPruebas).param("rol", "CLIENTE")
        ).andExpect(flash().attributeExists("error"));
        assertTrue(repoUsuarios.findOneById(adminPruebas).orElseThrow().isActivo());
        mvc.perform(
            post("/admin/usuarios/{id}/guardar", cliente.getId())
                .param("rol", "inventado")
                .param("activo", "true")
        ).andExpect(flash().attributeExists("error"));
        mvc.perform(
            post("/admin/usuarios/{id}/guardar", cliente.getId())
                .param("rol", "PROPIETARIO")
                .param("activo", "true")
        ).andExpect(flash().attributeExists("mensaje"));
        assertEquals("PROPIETARIO", cliente.getRol().getNombre());
        libre
            .perform(get("/api/servicios").header("Authorization", "Bearer " + viejo))
            .andExpect(status().isUnauthorized());
        String nuevo = tokenPara(cliente.getId());
        var sesion = new org.springframework.mock.web.MockHttpSession();
        sesion.setAttribute("usuarioId", cliente.getId());
        sesion.setAttribute("versionSesion", cliente.getVersionToken());
        sesion.setAttribute("csrf", "cliente-token");
        libre.perform(get("/admin/usuarios").session(sesion)).andExpect(status().isForbidden());
        libre
            .perform(
                post("/admin/usuarios/{id}/guardar", adminPruebas)
                    .session(sesion)
                    .param("_csrf", "cliente-token")
                    .param("rol", "CLIENTE")
            )
            .andExpect(status().isForbidden());
        libre.perform(get("/propietario").session(sesion)).andExpect(status().isOk());
        adminUsuarios.actualizar(cliente.getId(), "PROPIETARIO", false, adminPruebas);
        libre
            .perform(get("/api/servicios").header("Authorization", "Bearer " + nuevo))
            .andExpect(status().isUnauthorized());
        libre.perform(get("/propietario").session(sesion)).andExpect(redirectedUrl("/login"));
        assertTrue(usuarioService.validarLogin("gestion@example.com", "cliente123").isEmpty());
        libre
            .perform(
                post("/api/auth/login")
                    .contentType("application/json")
                    .content("{\"correo\":\"gestion@example.com\",\"password\":\"cliente123\"}")
            )
            .andExpect(status().isUnauthorized());
        adminUsuarios.actualizar(cliente.getId(), "PROPIETARIO", true, adminPruebas);
        libre
            .perform(get("/api/servicios").header("Authorization", "Bearer " + nuevo))
            .andExpect(status().isUnauthorized());
        assertTrue(usuarioService.validarLogin("gestion@example.com", "cliente123").isPresent());
        mvc.perform(post("/sesion/token-api"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.access_token").isNotEmpty());
    }

    @Test
    @org.springframework.transaction.annotation.Transactional
    void apiJwtExponeSoloCatalogoYValidaFiltros() throws Exception {
        var espacio = espacioParaRevision();
        var publico = org.springframework.test.web.servlet.setup.MockMvcBuilders.webAppContextSetup(
            webContext
        )
            .apply(
                org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity()
            )
            .defaultRequest(get("/").header("Authorization", "Bearer " + tokenPara(adminPruebas)))
            .build();
        publico
            .perform(
                org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(
                    "/api/v1/espacios/{id}",
                    espacio.getId()
                )
            )
            .andExpect(
                org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk()
            )
            .andExpect(
                org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath(
                    "$.moneda"
                ).value("PEN")
            )
            .andExpect(
                org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath(
                    "$.precioPorHora"
                ).value(45.50)
            )
            .andExpect(
                org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath(
                    "$.usuarios"
                ).doesNotExist()
            )
            .andExpect(
                org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath(
                    "$.reservas"
                ).doesNotExist()
            );
        publico
            .perform(
                org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(
                    "/api/v1/espacios"
                ).param("categoriaId", espacio.getCategoria().getId().toString())
            )
            .andExpect(
                org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath(
                    "$.contenido[0].id"
                ).value(espacio.getId())
            );
        publico
            .perform(
                org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(
                    "/api/v1/categorias"
                )
            )
            .andExpect(
                org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk()
            );
        publico
            .perform(
                org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(
                    "/api/v1/espacios"
                ).param("categoriaId", "-1")
            )
            .andExpect(
                org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isBadRequest()
            );
        publico
            .perform(
                org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(
                    "/api/v1/espacios/-1"
                )
            )
            .andExpect(
                org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isNotFound()
            );
        publico
            .perform(
                org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(
                    "/api/v1/espacios"
                )
            )
            .andExpect(
                org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isMethodNotAllowed()
            );
    }

    @Test
    void sesionAutenticadaCargaRolSinTransaccionDePrueba() throws Exception {
        org.junit.jupiter.api.Assertions.assertFalse(
            org.springframework.transaction.support.TransactionSynchronizationManager.isActualTransactionActive()
        );
        mvc.perform(
            org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/")
        ).andExpect(
            org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk()
        );
        mvc.perform(
            org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(
                "/admin/categorias"
            )
        ).andExpect(
            org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk()
        );
    }

    @Test
    @org.springframework.transaction.annotation.Transactional
    void sesionesPermisosCsrfMigracionEHistorial() throws Exception {
        var libre = sinSesion();
        libre
            .perform(
                org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(
                    "/administracion"
                )
            )
            .andExpect(
                org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl(
                    "/login"
                )
            );
        libre
            .perform(
                org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/reservas")
            )
            .andExpect(
                org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl(
                    "/login"
                )
            );
        var rol = new com.spacehub.model.Rol(null, "CLIENTE");
        entityManager.persist(rol);
        var cliente = new com.spacehub.model.Usuario(
            null,
            "Ana",
            "Prueba",
            "ana@example.com",
            "999000000",
            "antigua123",
            rol
        );
        entityManager.persist(cliente);
        entityManager.flush();
        var sesion = (org.springframework.mock.web.MockHttpSession) libre
            .perform(
                org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/login")
            )
            .andExpect(
                org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk()
            )
            .andReturn()
            .getRequest()
            .getSession();
        String token = (String) sesion.getAttribute("csrf");
        String anteriorId = sesion.getId();
        libre
            .perform(
                org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/login")
                    .session(sesion)
                    .param("correo", "ana@example.com")
                    .param("password", "antigua123")
            )
            .andExpect(
                org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isForbidden()
            );
        libre
            .perform(
                org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/login")
                    .session(sesion)
                    .param("_csrf", token)
                    .param("correo", "ana@example.com")
                    .param("password", "incorrecta")
            )
            .andExpect(
                org.springframework.test.web.servlet.result.MockMvcResultMatchers.model().attributeExists(
                    "error"
                )
            );
        org.junit.jupiter.api.Assertions.assertEquals("antigua123", cliente.getPassword());
        var acceso = libre
            .perform(
                org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/login")
                    .session(sesion)
                    .param("_csrf", token)
                    .param("correo", "ana@example.com")
                    .param("password", "antigua123")
            )
            .andExpect(
                org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl("/")
            )
            .andReturn();
        var conectada = (org.springframework.mock.web.MockHttpSession) acceso
            .getRequest()
            .getSession();
        org.junit.jupiter.api.Assertions.assertNotEquals(anteriorId, conectada.getId());
        org.junit.jupiter.api.Assertions.assertEquals(
            cliente.getId(),
            conectada.getAttribute("usuarioId")
        );
        org.junit.jupiter.api.Assertions.assertTrue(cliente.getPassword().startsWith("$2"));
        org.junit.jupiter.api.Assertions.assertTrue(
            usuarioService.validarLogin("ana@example.com", "antigua123").isPresent()
        );
        for (String ruta : java.util.List.of(
            "/administracion",
            "/admin/categorias",
            "/admin/servicios/nuevo"
        ))
            libre
                .perform(
                    org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(
                        ruta
                    ).session(conectada)
                )
                .andExpect(
                    org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isForbidden()
                );
        var categoria = new com.spacehub.model.Categoria(null, "Sesion", "bi-house", "");
        entityManager.persist(categoria);
        var espacio = new com.spacehub.model.Servicio(
            null,
            "Espacio sesion",
            categoria,
            "Lima",
            "Direccion",
            "",
            20,
            5,
            "Disponible",
            "",
            "",
            new java.util.ArrayList<>(),
            null
        );
        entityManager.persist(espacio);
        entityManager.flush();
        var otro = new com.spacehub.model.Usuario(
            null,
            "Otro",
            "Cliente",
            "otro@example.com",
            "999000001",
            "demo12345",
            rol
        );
        entityManager.persist(otro);
        entityManager.flush();
        reservaService.crearReserva(
            espacio.getId(),
            otro.getId(),
            java.time.LocalDate.now(java.time.ZoneId.of("America/Lima")).plusDays(30),
            java.time.LocalTime.of(9, 0),
            java.time.LocalTime.of(10, 0)
        );
        libre
            .perform(
                org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(
                    "/reservas"
                )
                    .session(conectada)
                    .param("_csrf", (String) conectada.getAttribute("csrf"))
                    .param("servicioId", espacio.getId().toString())
                    .param(
                        "fecha",
                        java.time.LocalDate.now(java.time.ZoneId.of("America/Lima"))
                            .plusDays(4)
                            .toString()
                    )
                    .param("horaInicio", "10:00")
                    .param("horaFin", "11:00")
                    .param("clienteCorreo", "otro@example.com")
                    .param("usuarioId", otro.getId().toString())
            )
            .andExpect(
                org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl(
                    "/reservas"
                )
            );
        org.junit.jupiter.api.Assertions.assertEquals(
            1,
            reservaService.listarPorUsuario(cliente.getId()).size()
        );
        libre
            .perform(
                org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(
                    "/reservas"
                ).session(conectada)
            )
            .andExpect(
                org.springframework.test.web.servlet.result.MockMvcResultMatchers.content().string(
                    org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("Otro Cliente"))
                )
            );
        libre
            .perform(
                org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(
                    "/logout"
                ).session(conectada)
            )
            .andExpect(
                org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isForbidden()
            );
        libre
            .perform(
                org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/logout")
                    .session(conectada)
                    .param("_csrf", (String) conectada.getAttribute("csrf"))
            )
            .andExpect(
                org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl(
                    "/login"
                )
            );
        org.junit.jupiter.api.Assertions.assertTrue(conectada.isInvalid());
    }

    @Test
    @org.springframework.transaction.annotation.Transactional
    void registroValidaYGuardaHashSinPermitirRolAdmin() throws Exception {
        var libre = sinSesion();
        entityManager.persist(new com.spacehub.model.Rol(null, "CLIENTE"));
        entityManager.flush();
        var sesion = (org.springframework.mock.web.MockHttpSession) libre
            .perform(
                org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/registro")
            )
            .andExpect(
                org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk()
            )
            .andReturn()
            .getRequest()
            .getSession();
        String token = (String) sesion.getAttribute("csrf");
        libre
            .perform(
                org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(
                    "/registro"
                )
                    .session(sesion)
                    .param("_csrf", token)
                    .param("nombres", "x")
                    .param("apellidos", "")
                    .param("correo", "invalido")
                    .param("telefono", "123")
                    .param("password", "corta")
                    .param("tipo", "admin")
            )
            .andExpect(
                org.springframework.test.web.servlet.result.MockMvcResultMatchers.model().attributeHasFieldErrors(
                    "registroForm",
                    "nombres",
                    "apellidos",
                    "correo",
                    "telefono",
                    "password",
                    "tipo",
                    "terminos"
                )
            );
        libre
            .perform(
                org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(
                    "/registro"
                )
                    .session(sesion)
                    .param("_csrf", token)
                    .param("nombres", "Nueva")
                    .param("apellidos", "Cliente")
                    .param("correo", "NUEVA@example.com")
                    .param("telefono", "999000000")
                    .param("password", "nueva12345")
                    .param("tipo", "cliente")
                    .param("terminos", "true")
                    .param("rol", "ADMIN")
            )
            .andExpect(
                org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl(
                    "/login"
                )
            );
        var u = usuarioService.validarLogin("nueva@example.com", "nueva12345").orElseThrow();
        org.junit.jupiter.api.Assertions.assertEquals("CLIENTE", u.getRol().getNombre());
        org.junit.jupiter.api.Assertions.assertTrue(u.getPassword().startsWith("$2"));
    }

    @Test
    void cuentasDelSeedTienenHashYConservanSusClavesDeDemostracion() throws Exception {
        String sql = java.nio.file.Files.readString(
            java.nio.file.Path.of("database", "02_seed.sql")
        );
        var hashes = java.util.regex.Pattern.compile("'(\\$2[aby]\\$[^']+)'").matcher(sql);
        var encoder = new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder();
        int cantidad = 0;
        while (hashes.find()) {
            org.junit.jupiter.api.Assertions.assertTrue(
                encoder.matches(cantidad == 0 ? "admin123" : "demo12345", hashes.group(1))
            );
            cantidad++;
        }
        org.junit.jupiter.api.Assertions.assertEquals(4, cantidad);
        org.junit.jupiter.api.Assertions.assertFalse(sql.contains("'admin123'"));
        org.junit.jupiter.api.Assertions.assertFalse(sql.contains("'demo12345'"));
    }

    @Test
    void preAuthorizeExigeElRolAunqueSeLlameAlMetodoDirectamente() {
        // Sin pasar por las reglas de URL: @PreAuthorize debe bloquear al rol equivocado.
        var contexto = org.springframework.security.core.context.SecurityContextHolder.getContext();
        try {
            contexto.setAuthentication(
                new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(
                    1L,
                    null,
                    java.util.List.of(
                        new org.springframework.security.core.authority.SimpleGrantedAuthority(
                            "ROLE_CLIENTE"
                        )
                    )
                )
            );
            assertThrows(org.springframework.security.access.AccessDeniedException.class, () ->
                categoriaController.listar(new org.springframework.ui.ExtendedModelMap())
            );
            assertThrows(org.springframework.security.access.AccessDeniedException.class, () ->
                propietarioController.reservas(
                    0,
                    new org.springframework.mock.web.MockHttpSession(),
                    new org.springframework.ui.ExtendedModelMap()
                )
            );
            contexto.setAuthentication(
                new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(
                    1L,
                    null,
                    java.util.List.of(
                        new org.springframework.security.core.authority.SimpleGrantedAuthority(
                            "ROLE_ADMIN"
                        )
                    )
                )
            );
            assertEquals(
                "admin/categorias",
                categoriaController.listar(new org.springframework.ui.ExtendedModelMap())
            );
        } finally {
            org.springframework.security.core.context.SecurityContextHolder.clearContext();
        }
    }
}

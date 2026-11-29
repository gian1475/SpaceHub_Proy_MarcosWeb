package com.spacehub;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.spacehub.config.SeguridadApi;
import com.spacehub.repository.RolRepository;
import com.spacehub.repository.UsuarioRepository;
import com.spacehub.service.UsuarioService;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

class ConfiguracionTests {

    @Test
    void produccionExigeClaveJwtConfigurada() {
        var configuracion = new SeguridadApi(mock(UsuarioRepository.class));
        assertThrows(IllegalArgumentException.class, () ->
            ReflectionTestUtils.invokeMethod(configuracion, "claveJwt", "", true)
        );
        assertNotNull(ReflectionTestUtils.invokeMethod(configuracion, "claveJwt", "", false));
    }

    @Test
    void deshabilitarCompatibilidadImpideLoginConClavePlana() {
        var usuarios = mock(UsuarioRepository.class);
        var usuario = new com.spacehub.model.Usuario(
            1L,
            "Ana",
            "Prueba",
            "ana@example.com",
            "",
            "antigua123",
            new com.spacehub.model.Rol(1L, "CLIENTE")
        );
        when(usuarios.findByCorreoIgnoreCase("ana@example.com")).thenReturn(
            java.util.Optional.of(usuario)
        );
        var servicio = new UsuarioService(
            usuarios,
            mock(RolRepository.class),
            new BCryptPasswordEncoder()
        );
        ReflectionTestUtils.setField(servicio, "permitirClaveAntigua", false);
        assertTrue(servicio.validarLogin("ana@example.com", "antigua123").isEmpty());
        verify(usuarios, never()).save(any());
    }
}

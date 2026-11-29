package com.spacehub.config;

import com.spacehub.model.Usuario;
import com.spacehub.service.UsuarioService;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

/**
 * Verifica correo y contraseña (BCrypt) contra MySQL. La usan el login web y POST /api/auth/login,
 * así que ambos canales tratan igual las credenciales, los roles y las cuentas desactivadas.
 */
public class AutenticacionUsuario implements AuthenticationProvider {

    /** BCrypt solo considera los primeros 72 bytes de la contraseña. */
    private static final int MAX_BYTES_PASSWORD = 72;
    private static final int MAX_CORREO = 100;

    private final UsuarioService usuarios;

    public AutenticacionUsuario(UsuarioService usuarios) {
        this.usuarios = usuarios;
    }

    @Override
    public Authentication authenticate(Authentication entrada) {
        String correo = entrada.getName();
        String password = entrada.getCredentials() instanceof String clave ? clave : "";
        if (!formatoValido(correo, password)) {
            throw new BadCredentialsException("Credenciales incorrectas");
        }
        Usuario usuario = usuarios
            .validarLogin(correo, password)
            .orElseThrow(() -> new BadCredentialsException("Credenciales incorrectas"));
        return new UsernamePasswordAuthenticationToken(
            usuario,
            null,
            List.of(new SimpleGrantedAuthority("ROLE_" + usuario.getRol().getNombre()))
        );
    }

    private static boolean formatoValido(String correo, String password) {
        return (
            !correo.isBlank() &&
            correo.length() <= MAX_CORREO &&
            !password.isEmpty() &&
            password.getBytes(StandardCharsets.UTF_8).length <= MAX_BYTES_PASSWORD
        );
    }

    @Override
    public boolean supports(Class<?> tipo) {
        return UsernamePasswordAuthenticationToken.class.isAssignableFrom(tipo);
    }
}

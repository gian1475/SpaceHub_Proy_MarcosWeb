package com.spacehub.controller;

import com.spacehub.model.Usuario;
import com.spacehub.repository.UsuarioRepository;
import com.spacehub.service.TokenService;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.Map;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AuthApiController {

    private final AuthenticationManager autenticacion;
    private final TokenService tokens;
    private final UsuarioRepository usuarios;

    public AuthApiController(
        AuthenticationManager autenticacion,
        TokenService tokens,
        UsuarioRepository usuarios
    ) {
        this.autenticacion = autenticacion;
        this.tokens = tokens;
        this.usuarios = usuarios;
    }

    public record Login(
        @NotBlank @Email @Size(max = 100) String correo,
        @NotBlank @Size(max = 72) String password
    ) {}

    /** Valida las credenciales con el mismo AuthenticationManager de la web y devuelve un JWT. */
    @PostMapping("/api/auth/login")
    public ResponseEntity<?> login(@Valid @RequestBody Login entrada) {
        try {
            var acceso = autenticacion.authenticate(
                new UsernamePasswordAuthenticationToken(entrada.correo(), entrada.password())
            );
            return sinCache(tokens.emitir((Usuario) acceso.getPrincipal()));
        } catch (AuthenticationException ex) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(
                Map.of("mensaje", "Correo o contraseña incorrectos.")
            );
        }
    }

    /** Emite un JWT para la página /consulta-api a partir de la sesión web (protegida con CSRF). */
    @PostMapping("/sesion/token-api")
    public ResponseEntity<TokenService.Token> tokenDeSesion(HttpSession session) {
        Usuario usuario = usuarios
            .findOneById((Long) session.getAttribute("usuarioId"))
            .orElseThrow();
        return sinCache(tokens.emitir(usuario));
    }

    private static <T> ResponseEntity<T> sinCache(T cuerpo) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(cuerpo);
    }
}

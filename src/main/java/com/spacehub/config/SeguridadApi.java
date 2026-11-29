package com.spacehub.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import com.spacehub.model.Usuario;
import com.spacehub.repository.UsuarioRepository;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.math.BigDecimal;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;

/** Seguridad de la API REST (/api/**): sin sesión, sin CSRF y con tokens JWT firmados con HS256. */
@Configuration
public class SeguridadApi {

    public static final String EMISOR = "spacehub";
    private static final int BYTES_MINIMOS_CLAVE = 32;
    private static final ObjectMapper JSON = new ObjectMapper();

    private final UsuarioRepository usuarios;

    public SeguridadApi(UsuarioRepository usuarios) {
        this.usuarios = usuarios;
    }

    /** Clave de SPACEHUB_JWT_SECRET (Base64); si no existe, se genera una aleatoria al arrancar. */
    @Bean
    SecretKey claveJwt(
        @Value("${SPACEHUB_JWT_SECRET:}") String configurada,
        @Value("${spacehub.jwt.require-secret:false}") boolean exigirClave
    ) {
        byte[] bytes;
        if (configurada.isBlank() && exigirClave) {
            throw new IllegalArgumentException(
                "Configura SPACEHUB_JWT_SECRET antes de iniciar en produccion."
            );
        }
        if (configurada.isBlank()) {
            bytes = new byte[BYTES_MINIMOS_CLAVE];
            new SecureRandom().nextBytes(bytes);
        } else {
            bytes = Base64.getDecoder().decode(configurada);
            if (bytes.length < BYTES_MINIMOS_CLAVE) {
                throw new IllegalArgumentException(
                    "SPACEHUB_JWT_SECRET requiere al menos 32 bytes en Base64."
                );
            }
        }
        return new SecretKeySpec(bytes, "HmacSHA256");
    }

    @Bean
    JwtEncoder jwtEncoder(SecretKey claveJwt) {
        return new NimbusJwtEncoder(new ImmutableSecret<>(claveJwt));
    }

    /** Comprueba firma, vencimiento e emisor del token. */
    @Bean
    JwtDecoder jwtDecoder(SecretKey claveJwt) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(claveJwt)
            .macAlgorithm(MacAlgorithm.HS256)
            .build();
        decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(EMISOR));
        return decoder;
    }

    @Bean
    @Order(1)
    SecurityFilterChain api(HttpSecurity http) throws Exception {
        AuthenticationEntryPoint sinToken = (request, response, ex) ->
            responderError(response, 401, "Se requiere un token válido.");
        AccessDeniedHandler sinPermiso = (request, response, ex) ->
            responderError(response, 403, "No tienes permiso para esta operación.");

        http.securityMatcher("/api/**")
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .csrf(c -> c.disable())
            .requestCache(c -> c.disable())
            .authorizeHttpRequests(a ->
                a
                    .requestMatchers(HttpMethod.POST, "/api/auth/login")
                    .permitAll()
                    .requestMatchers("/api/admin/**")
                    .hasRole("ADMIN")
                    .anyRequest()
                    .authenticated()
            )
            .oauth2ResourceServer(o ->
                o
                    .authenticationEntryPoint(sinToken)
                    .accessDeniedHandler(sinPermiso)
                    .jwt(j -> j.jwtAuthenticationConverter(this::autenticarToken))
            )
            .exceptionHandling(e ->
                e.authenticationEntryPoint(sinToken).accessDeniedHandler(sinPermiso)
            );
        return http.build();
    }

    /**
     * Tras validar la firma, vuelve a leer al usuario en MySQL: la cuenta debe seguir activa
     * y el claim "version" debe coincidir con version_token. El rol aplicado es el actual.
     */
    private JwtAuthenticationToken autenticarToken(Jwt jwt) {
        Usuario usuario = buscarUsuario(jwt.getSubject());
        if (
            usuario == null ||
            !usuario.isActivo() ||
            jwt.getExpiresAt() == null ||
            !versionVigente(jwt.getClaims().get("version"), usuario)
        ) {
            throw new InvalidBearerTokenException("La cuenta o el token ya no están habilitados.");
        }
        return new JwtAuthenticationToken(
            jwt,
            List.of(new SimpleGrantedAuthority("ROLE_" + usuario.getRol().getNombre()))
        );
    }

    private Usuario buscarUsuario(String subject) {
        try {
            return usuarios.findOneById(Long.valueOf(subject)).orElse(null);
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    /** Solo acepta un número igual a version_token (rechaza textos y decimales como 0.5). */
    private static boolean versionVigente(Object version, Usuario usuario) {
        return (
            version instanceof Number numero &&
            new BigDecimal(numero.toString()).compareTo(
                BigDecimal.valueOf(usuario.getVersionToken())
            ) == 0
        );
    }

    private static void responderError(
        HttpServletResponse response,
        int status,
        String mensaje
    ) throws IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        if (status == 401) {
            response.setHeader("WWW-Authenticate", "Bearer");
        }
        JSON.writeValue(response.getWriter(), Map.of("mensaje", mensaje));
    }
}

package com.spacehub.service;

import com.spacehub.config.SeguridadApi;
import com.spacehub.model.Usuario;
import java.time.Instant;
import java.util.UUID;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

/** Emite tokens JWT firmados con HS256 y una vigencia de una hora. */
@Service
public class TokenService {
    private static final long VIGENCIA_SEGUNDOS = 3600;
    private final JwtEncoder encoder;

    public TokenService(JwtEncoder encoder) {
        this.encoder = encoder;
    }

    /** Respuesta de /api/auth/login con los nombres de campo del estándar OAuth2. */
    public record Token(String access_token, String token_type, long expires_in) {}

    public Token emitir(Usuario usuario) {
        Instant ahora = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(SeguridadApi.EMISOR)
                .subject(usuario.getId().toString())
                .issuedAt(ahora)
                .expiresAt(ahora.plusSeconds(VIGENCIA_SEGUNDOS))
                .id(UUID.randomUUID().toString())
                .claim("rol", usuario.getRol().getNombre())
                .claim("version", usuario.getVersionToken())
                .build();
        String jwt = encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
        return new Token(jwt, "Bearer", VIGENCIA_SEGUNDOS);
    }
}

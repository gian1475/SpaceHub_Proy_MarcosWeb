package com.spacehub.config;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.util.UUID;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.security.web.csrf.DefaultCsrfToken;

/**
 * Guarda el token CSRF como texto en el atributo de sesión "csrf".
 * Las plantillas lo leen con ${session.csrf} y CsrfFilter lo exige en cada POST.
 */
public class CsrfEnSesion implements CsrfTokenRepository {

    static final String ATRIBUTO = "csrf";
    private static final String CABECERA = "X-CSRF-TOKEN";
    private static final String PARAMETRO = "_csrf";

    /** Devuelve el token de la sesión y lo crea si todavía no existe. */
    public static String token(HttpSession session) {
        if (session.getAttribute(ATRIBUTO) == null) {
            session.setAttribute(ATRIBUTO, UUID.randomUUID().toString());
        }
        return (String) session.getAttribute(ATRIBUTO);
    }

    @Override
    public CsrfToken generateToken(HttpServletRequest request) {
        return new DefaultCsrfToken(CABECERA, PARAMETRO, UUID.randomUUID().toString());
    }

    @Override
    public void saveToken(
        CsrfToken token,
        HttpServletRequest request,
        HttpServletResponse response
    ) {
        if (token != null) {
            request.getSession().setAttribute(ATRIBUTO, token.getToken());
        } else if (request.getSession(false) != null) {
            request.getSession(false).removeAttribute(ATRIBUTO);
        }
    }

    @Override
    public CsrfToken loadToken(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null && session.getAttribute(ATRIBUTO) instanceof String valor) {
            return new DefaultCsrfToken(CABECERA, PARAMETRO, valor);
        }
        return null;
    }
}

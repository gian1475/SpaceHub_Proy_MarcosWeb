package com.spacehub.config;

import com.spacehub.model.Usuario;
import com.spacehub.repository.UsuarioRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.util.List;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * En cada petición vuelve a leer al usuario de la sesión desde MySQL.
 * Si la cuenta se desactivó o su versión cambió, la sesión deja de estar autenticada;
 * si sigue vigente, registra su rol actual en el SecurityContext.
 */
public class FiltroSesionUsuario extends OncePerRequestFilter {

    private final UsuarioRepository usuarios;

    public FiltroSesionUsuario(UsuarioRepository usuarios) {
        this.usuarios = usuarios;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String ruta = request.getServletPath();
        return (
            ruta.startsWith("/css/") ||
            ruta.startsWith("/js/") ||
            ruta.startsWith("/images/") ||
            ruta.equals("/favicon.ico")
        );
    }

    @Override
    protected void doFilterInternal(
        HttpServletRequest request,
        HttpServletResponse response,
        FilterChain chain
    ) throws IOException, ServletException {
        cargarTokenCsrf(request);
        HttpSession session = request.getSession(false);
        if (session != null && session.getAttribute("usuarioId") instanceof Long id) {
            Usuario usuario = usuarios.findOneById(id).orElse(null);
            if (sesionVigente(usuario, session)) {
                autenticar(usuario, session);
            } else {
                cerrarSesion(session);
            }
        }
        chain.doFilter(request, response);
    }

    /** El token CSRF es diferido: se carga aquí para que se guarde en la sesión antes de renderizar. */
    private static void cargarTokenCsrf(HttpServletRequest request) {
        if (request.getAttribute(CsrfToken.class.getName()) instanceof CsrfToken token) {
            token.getToken();
        }
    }

    private static boolean sesionVigente(Usuario usuario, HttpSession session) {
        return (
            usuario != null &&
            usuario.isActivo() &&
            session.getAttribute("versionSesion") instanceof Long version &&
            version == usuario.getVersionToken()
        );
    }

    private static void autenticar(Usuario usuario, HttpSession session) {
        String rol = usuario.getRol().getNombre();
        session.setAttribute("usuarioNombre", usuario.getNombres());
        session.setAttribute("usuarioRol", rol);
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(
            new UsernamePasswordAuthenticationToken(
                usuario.getId(),
                null,
                List.of(new SimpleGrantedAuthority("ROLE_" + rol))
            )
        );
        SecurityContextHolder.setContext(context);
    }

    private static void cerrarSesion(HttpSession session) {
        for (String atributo : List.of(
            "usuarioId",
            "usuarioNombre",
            "usuarioRol",
            "versionSesion"
        )) {
            session.removeAttribute(atributo);
        }
        SecurityContextHolder.clearContext();
    }
}

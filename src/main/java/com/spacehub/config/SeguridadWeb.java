package com.spacehub.config;

import com.spacehub.repository.UsuarioRepository;
import com.spacehub.service.UsuarioService;
import jakarta.servlet.DispatcherType;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;

/**
 * Seguridad de las páginas Thymeleaf: sesión HTTP, token CSRF y reglas por rol.
 * {@code @EnableMethodSecurity} activa además {@code @PreAuthorize} en los controladores:
 * si una regla de URL se omitiera por error, el método sigue exigiendo el rol.
 */
@Configuration
@EnableMethodSecurity
public class SeguridadWeb {

    @Bean
    public BCryptPasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }

    @Bean
    AuthenticationManager autenticacion(UsuarioService usuarios) {
        return new ProviderManager(new AutenticacionUsuario(usuarios));
    }

    @Bean
    SecurityFilterChain seguridad(HttpSecurity http, UsuarioRepository usuarios) throws Exception {
        http.csrf(c ->
            c
                .csrfTokenRepository(new CsrfEnSesion())
                .csrfTokenRequestHandler(new CsrfTokenRequestAttributeHandler())
        )
            .addFilterBefore(new FiltroSesionUsuario(usuarios), AnonymousAuthenticationFilter.class)
            .authorizeHttpRequests(a ->
                a
                    .dispatcherTypeMatchers(DispatcherType.ERROR, DispatcherType.FORWARD)
                    .permitAll()
                    .requestMatchers("/administracion", "/administracion/**", "/admin", "/admin/**")
                    .hasRole("ADMIN")
                    .requestMatchers("/propietario", "/propietario/**")
                    .hasRole("PROPIETARIO")
                    .requestMatchers(
                        "/reservas",
                        "/reservas/**",
                        "/consulta-api",
                        "/sesion/token-api"
                    )
                    .authenticated()
                    .anyRequest()
                    .permitAll()
            )
            .exceptionHandling(e ->
                e.authenticationEntryPoint((request, response, ex) ->
                    response.sendRedirect(request.getContextPath() + "/login")
                )
            )
            .requestCache(c -> c.disable())
            .formLogin(c -> c.disable())
            .httpBasic(c -> c.disable())
            .logout(c -> c.disable())
            .headers(h -> h.frameOptions(f -> f.sameOrigin()));
        return http.build();
    }
}

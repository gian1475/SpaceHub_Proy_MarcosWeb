package com.spacehub.controller;

import com.spacehub.config.CsrfEnSesion;
import com.spacehub.form.RegistroForm;
import com.spacehub.model.Usuario;
import com.spacehub.service.UsuarioService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.beans.propertyeditors.StringTrimmerEditor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class AuthController {

    private final UsuarioService usuarios;
    private final AuthenticationManager autenticacion;

    public AuthController(UsuarioService usuarios, AuthenticationManager autenticacion) {
        this.usuarios = usuarios;
        this.autenticacion = autenticacion;
    }

    @InitBinder("registroForm")
    public void binder(WebDataBinder binder) {
        binder.setAllowedFields(
            "nombres",
            "apellidos",
            "correo",
            "telefono",
            "tipo",
            "password",
            "terminos"
        );
        for (String campo : List.of("nombres", "apellidos", "correo", "telefono", "tipo")) {
            binder.registerCustomEditor(String.class, campo, new StringTrimmerEditor(false));
        }
    }

    @GetMapping("/login")
    public String login() {
        return "login";
    }

    @PostMapping("/login")
    public String entrar(
        @RequestParam String correo,
        @RequestParam String password,
        HttpServletRequest request,
        Model model,
        RedirectAttributes flash
    ) {
        Usuario usuario;
        try {
            var resultado = autenticacion.authenticate(
                new UsernamePasswordAuthenticationToken(correo, password)
            );
            usuario = (Usuario) resultado.getPrincipal();
        } catch (AuthenticationException ex) {
            model.addAttribute("error", "Correo o contraseña incorrectos.");
            return "login";
        }
        iniciarSesion(request, usuario);
        flash.addFlashAttribute("mensaje", "¡Bienvenido, " + usuario.getNombres() + "!");
        return switch (usuario.getRol().getNombre()) {
            case "ADMIN" -> "redirect:/administracion";
            case "PROPIETARIO" -> "redirect:/propietario";
            default -> "redirect:/";
        };
    }

    /** Descarta la sesión anterior y crea una nueva para evitar la fijación de sesión. */
    private static void iniciarSesion(HttpServletRequest request, Usuario usuario) {
        HttpSession anterior = request.getSession(false);
        if (anterior != null) {
            anterior.invalidate();
        }
        HttpSession session = request.getSession(true);
        session.setAttribute("usuarioId", usuario.getId());
        session.setAttribute("usuarioNombre", usuario.getNombres());
        session.setAttribute("usuarioRol", usuario.getRol().getNombre());
        session.setAttribute("versionSesion", usuario.getVersionToken());
        CsrfEnSesion.token(session);
    }

    @PostMapping("/logout")
    public String salir(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        return "redirect:/login";
    }

    @GetMapping("/registro")
    public String registro(Model model) {
        model.addAttribute("registroForm", new RegistroForm());
        return "registro";
    }

    @PostMapping("/registro")
    public String registrar(
        @Valid @ModelAttribute RegistroForm registroForm,
        BindingResult errores,
        RedirectAttributes flash
    ) {
        if (errores.hasErrors()) {
            return "registro";
        }
        if (!registrarUsuario(registroForm)) {
            errores.rejectValue("correo", "duplicado", "El correo ya se encuentra registrado.");
            return "registro";
        }
        flash.addFlashAttribute("mensaje", "Cuenta registrada correctamente. Inicia sesión.");
        return "redirect:/login";
    }

    /** Devuelve false si el correo ya existe (incluso si otro registro lo tomó al mismo tiempo). */
    private boolean registrarUsuario(RegistroForm f) {
        try {
            return usuarios.registrarUsuario(
                f.getNombres(),
                f.getApellidos(),
                f.getCorreo(),
                f.getTelefono(),
                f.getTipo(),
                f.getPassword()
            );
        } catch (DataIntegrityViolationException ex) {
            return false;
        }
    }
}

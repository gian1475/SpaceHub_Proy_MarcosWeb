package com.spacehub.controller;

import com.spacehub.form.ServicioForm;
import com.spacehub.repository.UsuarioRepository;
import com.spacehub.service.ReservaService;
import com.spacehub.service.ServicioService;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Panel del PROPIETARIO: solo ve y modifica sus propios espacios y las solicitudes que reciben. */
@Controller
@PreAuthorize("hasRole('PROPIETARIO')")
@RequestMapping("/propietario")
public class PropietarioController {

    private final ServicioService espacios;
    private final UsuarioRepository usuarios;
    private final ReservaService reservas;

    public PropietarioController(
        ServicioService espacios,
        UsuarioRepository usuarios,
        ReservaService reservas
    ) {
        this.espacios = espacios;
        this.usuarios = usuarios;
        this.reservas = reservas;
    }

    @InitBinder("servicioForm")
    public void binder(WebDataBinder binder) {
        FormulariosWeb.configurarServicio(binder);
    }

    @ModelAttribute
    public void prepararVista(Model model) {
        model.addAttribute("baseEspacios", "/propietario/espacios");
        model.addAttribute("volverEspacios", "/propietario");
        model.addAttribute("panelEspacios", "/propietario/reservas");
        model.addAttribute("vistaPropietario", true);
    }

    @GetMapping
    public String listar(
        @RequestParam(defaultValue = "0") int pagina,
        Model model,
        HttpSession session
    ) {
        var resultado = espacios.listarPropios(usuarioId(session), pagina);
        model.addAttribute("pagina", resultado);
        model.addAttribute("servicios", resultado.getContent());
        return "espacios-gestion";
    }

    @GetMapping("/espacios/nuevo")
    public String nuevo(Model model) {
        model.addAttribute("servicioForm", new ServicioForm());
        return formulario(model);
    }

    @GetMapping("/espacios/editar/{id}")
    public String editar(@PathVariable Long id, HttpSession session, Model model) {
        espacios.exigirPropietario(id, usuarioId(session));
        model.addAttribute("servicioForm", espacios.formulario(id));
        return formulario(model);
    }

    @PostMapping("/espacios/guardar")
    public String guardar(
        @Valid @ModelAttribute ServicioForm servicioForm,
        BindingResult errores,
        HttpSession session,
        Model model,
        RedirectAttributes flash
    ) {
        if (servicioForm.getId() != null) {
            espacios.exigirPropietario(servicioForm.getId(), usuarioId(session));
        }
        if (errores.hasErrors()) {
            return formulario(model);
        }
        try {
            espacios.guardarPropio(
                servicioForm,
                usuarios.findOneById(usuarioId(session)).orElseThrow()
            );
        } catch (ConcurrencyFailureException ex) {
            errores.reject("concurrencia", MensajesWeb.EDICION_DESACTUALIZADA);
            return formulario(model);
        } catch (IllegalArgumentException | DataIntegrityViolationException ex) {
            errores.reject(
                "datos",
                "No se pudo guardar. Revisa la categoría, imágenes y comodidades."
            );
            return formulario(model);
        }
        flash.addFlashAttribute("mensaje", "Tu espacio se guardó correctamente.");
        return "redirect:/propietario";
    }

    @PostMapping("/espacios/eliminar/{id}")
    public String eliminar(@PathVariable Long id, HttpSession session, RedirectAttributes flash) {
        try {
            espacios.eliminarPropio(id, usuarioId(session));
            flash.addFlashAttribute("mensaje", "Espacio eliminado.");
        } catch (IllegalArgumentException | DataIntegrityViolationException ex) {
            flash.addFlashAttribute(
                "error",
                "No se puede eliminar un espacio con reservas asociadas."
            );
        }
        return "redirect:/propietario";
    }

    @GetMapping("/reservas")
    public String reservas(
        @RequestParam(defaultValue = "0") int pagina,
        HttpSession session,
        Model model
    ) {
        var resultado = reservas.listarDePropietario(usuarioId(session), pagina);
        model.addAttribute("pagina", resultado);
        model.addAttribute("reservas", resultado.getContent());
        return "propietario/reservas";
    }

    @PostMapping("/reservas/{id}/estado")
    public String estado(
        @PathVariable Long id,
        @RequestParam String estado,
        HttpSession session,
        RedirectAttributes flash
    ) {
        try {
            reservas.cambiarEstadoPropio(id, estado, usuarioId(session));
            flash.addFlashAttribute("mensaje", "Solicitud actualizada.");
        } catch (IllegalArgumentException | ConcurrencyFailureException ex) {
            flash.addFlashAttribute(
                "error",
                "No se pudo cambiar el estado. Comprueba el horario y la disponibilidad del espacio."
            );
        }
        return "redirect:/propietario/reservas";
    }

    private static Long usuarioId(HttpSession session) {
        return (Long) session.getAttribute("usuarioId");
    }

    private String formulario(Model model) {
        model.addAttribute("categorias", espacios.listarCategorias());
        return "espacio-form";
    }
}

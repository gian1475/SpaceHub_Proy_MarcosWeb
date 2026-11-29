package com.spacehub.controller;

import com.spacehub.form.ServicioForm;
import com.spacehub.service.ServicioService;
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
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@PreAuthorize("hasRole('ADMIN')")
@RequestMapping("/admin/servicios")
public class AdminServicioController {

    private static final String LISTADO = "redirect:/admin/servicios";
    private final ServicioService servicios;

    public AdminServicioController(ServicioService servicios) {
        this.servicios = servicios;
    }

    /** Las vistas espacios-gestion y espacio-form se comparten con el panel del propietario. */
    @ModelAttribute
    public void prepararVista(Model model) {
        model.addAttribute("baseEspacios", "/admin/servicios");
        model.addAttribute("volverEspacios", "/admin/servicios");
        model.addAttribute("panelEspacios", "/administracion");
        model.addAttribute("vistaPropietario", false);
    }

    @InitBinder("servicioForm")
    public void binder(WebDataBinder binder) {
        FormulariosWeb.configurarServicio(binder);
    }

    @GetMapping
    public String listar(
        @org.springframework.web.bind.annotation.RequestParam(defaultValue = "0") int pagina,
        Model model
    ) {
        var resultado = servicios.listarPagina(pagina);
        model.addAttribute("pagina", resultado);
        model.addAttribute("servicios", resultado.getContent());
        return "espacios-gestion";
    }

    @GetMapping("/nuevo")
    public String nuevo(Model model) {
        model.addAttribute("servicioForm", new ServicioForm());
        return formulario(model);
    }

    @GetMapping("/editar/{id}")
    public String editar(@PathVariable Long id, Model model) {
        model.addAttribute("servicioForm", servicios.formulario(id));
        return formulario(model);
    }

    @PostMapping("/guardar")
    public String guardar(
        @Valid @ModelAttribute("servicioForm") ServicioForm form,
        BindingResult errores,
        Model model,
        RedirectAttributes flash
    ) {
        if (errores.hasErrors()) {
            return formulario(model);
        }
        try {
            servicios.guardar(form);
        } catch (ConcurrencyFailureException ex) {
            errores.reject("concurrencia", MensajesWeb.EDICION_DESACTUALIZADA);
            return formulario(model);
        } catch (IllegalArgumentException ex) {
            errores.reject("datos", ex.getMessage());
            return formulario(model);
        } catch (DataIntegrityViolationException ex) {
            errores.reject(
                "integridad",
                "Los datos relacionados cambiaron. Revise la categoría y vuelva a guardar."
            );
            return formulario(model);
        }
        flash.addFlashAttribute("mensaje", "Espacio guardado correctamente.");
        return LISTADO;
    }

    @PostMapping("/eliminar/{id}")
    public String eliminar(@PathVariable Long id, RedirectAttributes flash) {
        try {
            servicios.eliminar(id);
            flash.addFlashAttribute("mensaje", "Espacio eliminado correctamente.");
        } catch (IllegalArgumentException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        } catch (DataIntegrityViolationException ex) {
            flash.addFlashAttribute(
                "error",
                "No se puede eliminar el espacio porque tiene reservas asociadas."
            );
        }
        return LISTADO;
    }

    private String formulario(Model model) {
        model.addAttribute("categorias", servicios.listarCategorias());
        return "espacio-form";
    }
}

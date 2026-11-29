package com.spacehub.controller;

import com.spacehub.form.ReservaForm;
import com.spacehub.service.ConsultaEspaciosService;
import com.spacehub.service.ReservaService;
import jakarta.validation.Valid;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.http.HttpStatus;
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
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@PreAuthorize("hasRole('ADMIN')")
@RequestMapping("/admin/reservas")
public class AdminReservaController {

    private static final String LISTADO = "redirect:/admin/reservas";

    private final ReservaService reservas;
    private final ConsultaEspaciosService consultas;

    public AdminReservaController(ReservaService reservas, ConsultaEspaciosService consultas) {
        this.reservas = reservas;
        this.consultas = consultas;
    }

    @InitBinder("reservaForm")
    public void binder(WebDataBinder binder) {
        binder.setAllowedFields("id", "fecha", "horaInicio", "horaFin", "estado");
    }

    @GetMapping
    public String listar(
        @RequestParam(required = false) Long categoriaId,
        @RequestParam(required = false) Long espacioId,
        @RequestParam(defaultValue = "0") int pagina,
        Model model
    ) {
        var filtros = consultas.preparar(categoriaId, espacioId);
        model.addAttribute("categorias", filtros.categorias());
        model.addAttribute("espaciosFiltro", filtros.espaciosFiltro());
        model.addAttribute("categoriaId", filtros.categoriaId());
        model.addAttribute("espacioId", filtros.espacioId());
        var resultado = reservas.consultarListado(categoriaId, espacioId, pagina);
        model.addAttribute("pagina", resultado);
        model.addAttribute("reservas", resultado.getContent());
        return "admin/reservas";
    }

    @GetMapping("/editar/{id}")
    public String editar(@PathVariable Long id, Model model) {
        ReservaForm form = reservas.formulario(id);
        model.addAttribute("reservaForm", form);
        return formulario(form, model);
    }

    @PostMapping("/guardar")
    public String guardar(
        @Valid @ModelAttribute ReservaForm reservaForm,
        BindingResult errores,
        Model model,
        RedirectAttributes flash
    ) {
        if (reservaForm.getId() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
        if (errores.hasErrors()) {
            return formulario(reservaForm, model);
        }
        try {
            reservas.editar(reservaForm);
        } catch (IllegalArgumentException ex) {
            errores.reject("reserva", ex.getMessage());
            return formulario(reservaForm, model);
        } catch (ConcurrencyFailureException ex) {
            errores.reject("concurrencia", MensajesWeb.CONCURRENCIA);
            return formulario(reservaForm, model);
        }
        flash.addFlashAttribute("mensaje", "Reserva actualizada correctamente.");
        return LISTADO;
    }

    @PostMapping("/estado/{id}")
    public String estado(
        @PathVariable Long id,
        @RequestParam String estado,
        RedirectAttributes flash
    ) {
        try {
            reservas.cambiarEstado(id, estado);
            flash.addFlashAttribute("mensaje", "Estado actualizado correctamente.");
        } catch (IllegalArgumentException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        } catch (ConcurrencyFailureException ex) {
            flash.addFlashAttribute("error", MensajesWeb.CONCURRENCIA);
        }
        return LISTADO;
    }

    @PostMapping("/eliminar/{id}")
    public String eliminar(@PathVariable Long id, RedirectAttributes flash) {
        try {
            reservas.eliminar(id);
            flash.addFlashAttribute("mensaje", "Reserva eliminada correctamente.");
        } catch (ConcurrencyFailureException ex) {
            flash.addFlashAttribute("error", MensajesWeb.CONCURRENCIA);
        }
        return LISTADO;
    }

    private String formulario(ReservaForm form, Model model) {
        model.addAttribute("reserva", reservas.buscar(form.getId()));
        return "admin/reserva-form";
    }
}

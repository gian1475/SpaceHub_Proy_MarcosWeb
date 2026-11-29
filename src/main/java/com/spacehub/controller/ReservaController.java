package com.spacehub.controller;

import com.spacehub.form.SolicitudReservaForm;
import com.spacehub.model.Reserva;
import com.spacehub.service.ReservaService;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import java.util.Locale;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class ReservaController {

    private final ReservaService reservaService;

    public ReservaController(ReservaService reservaService) {
        this.reservaService = reservaService;
    }

    /** Historial del usuario de la sesión: el id nunca llega desde el navegador. */
    @GetMapping("/reservas")
    public String reservas(
        @org.springframework.web.bind.annotation.RequestParam(defaultValue = "0") int pagina,
        Model model,
        HttpSession session
    ) {
        var resultado = reservaService.listarPorUsuario(
            (Long) session.getAttribute("usuarioId"),
            pagina
        );
        model.addAttribute("pagina", resultado);
        model.addAttribute("reservas", resultado.getContent());
        return "reservas";
    }

    @InitBinder("solicitud")
    public void binder(WebDataBinder binder) {
        binder.setAllowedFields("servicioId", "fecha", "horaInicio", "horaFin");
    }

    @PostMapping("/reservas")
    public String crearReserva(
        @Valid @ModelAttribute("solicitud") SolicitudReservaForm solicitud,
        BindingResult errores,
        HttpSession session,
        RedirectAttributes flash
    ) {
        // Si hay error, el detalle vuelve a mostrar el horario elegido.
        flash.addFlashAttribute("reservaFecha", solicitud.getFecha());
        flash.addFlashAttribute("reservaInicio", solicitud.getHoraInicio());
        flash.addFlashAttribute("reservaFin", solicitud.getHoraFin());
        String regreso =
            solicitud.getServicioId() == null
                ? "redirect:/servicios"
                : "redirect:/servicios/" + solicitud.getServicioId();
        if (errores.hasErrors()) {
            flash.addFlashAttribute(
                "error",
                "Revisa la fecha y el horario: la reserva debe durar al menos una hora y terminar el mismo día."
            );
            return regreso;
        }
        try {
            Reserva nueva = reservaService.crearReserva(
                solicitud.getServicioId(),
                (Long) session.getAttribute("usuarioId"),
                solicitud.getFecha(),
                solicitud.getHoraInicio(),
                solicitud.getHoraFin()
            );
            flash.addFlashAttribute(
                "mensaje",
                String.format(
                    Locale.US,
                    "Solicitud #RES-%d registrada por S/ %.2f.",
                    nueva.getId(),
                    nueva.getTotal()
                )
            );
            return "redirect:/reservas";
        } catch (ConcurrencyFailureException ex) {
            flash.addFlashAttribute("error", MensajesWeb.CONCURRENCIA);
        } catch (IllegalArgumentException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return regreso;
    }
}

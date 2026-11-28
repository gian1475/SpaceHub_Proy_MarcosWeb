package com.spacehub.controller;

import com.spacehub.form.SolicitudReservaForm;
import com.spacehub.model.Reserva;
import com.spacehub.service.ReservaService;
import jakarta.validation.Valid;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Reservas del usuario dueño del token: el id sale del "sub" del JWT, nunca del cuerpo. */
@RestController
@RequestMapping({"/api/reservas", "/api/v1/reservas"})
@Transactional(readOnly = true)
public class ReservaApiController {
    private final ReservaService reservas;

    public ReservaApiController(ReservaService reservas) {
        this.reservas = reservas;
    }

    public record ReservaDTO(Long id, Long espacioId, String espacio, LocalDate fecha, LocalTime horaInicio,
            LocalTime horaFin, BigDecimal total, String estado) {
        static ReservaDTO desde(Reserva r) {
            return new ReservaDTO(r.getId(), r.getServicio().getId(), r.getServicio().getNombre(), r.getFecha(),
                    r.getHoraInicio(), r.getHoraFin(), r.getTotalDecimal(), r.getEstado());
        }
    }

    @GetMapping
    public List<ReservaDTO> propias(Authentication acceso) {
        return reservas.listarPorUsuario(usuarioId(acceso)).stream().map(ReservaDTO::desde).toList();
    }

    @PostMapping
    @Transactional
    public ResponseEntity<ReservaDTO> crear(@Valid @RequestBody SolicitudReservaForm entrada, Authentication acceso) {
        Reserva reserva = reservas.crearReserva(entrada.getServicioId(), usuarioId(acceso),
                entrada.getFecha(), entrada.getHoraInicio(), entrada.getHoraFin());
        return ResponseEntity.status(HttpStatus.CREATED).body(ReservaDTO.desde(reserva));
    }

    private static Long usuarioId(Authentication acceso) {
        return Long.valueOf(acceso.getName());
    }
}

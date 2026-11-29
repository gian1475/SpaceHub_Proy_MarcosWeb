package com.spacehub.controller;

import com.spacehub.dto.ReservaDTO;
import com.spacehub.form.SolicitudReservaForm;
import com.spacehub.service.ReservaService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Reservas del usuario dueño del token: el id sale del "sub" del JWT, nunca del cuerpo. */
@RestController
@RequestMapping({ "/api/reservas", "/api/v1/reservas" })
public class ReservaApiController {

    private final ReservaService reservas;

    public ReservaApiController(ReservaService reservas) {
        this.reservas = reservas;
    }

    @GetMapping
    public com.spacehub.dto.PaginaDTO<ReservaDTO> propias(
        Authentication acceso,
        @RequestParam(defaultValue = "0") int pagina,
        @RequestParam(defaultValue = "20") int tamano
    ) {
        return reservas.reservasApi(usuarioId(acceso), pagina, tamano);
    }

    @PostMapping
    public ResponseEntity<ReservaDTO> crear(
        @Valid @RequestBody SolicitudReservaForm entrada,
        Authentication acceso
    ) {
        ReservaDTO reserva = reservas.crearReservaApi(
            entrada.getServicioId(),
            usuarioId(acceso),
            entrada.getFecha(),
            entrada.getHoraInicio(),
            entrada.getHoraFin()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(reserva);
    }

    private static Long usuarioId(Authentication acceso) {
        return Long.valueOf(acceso.getName());
    }
}

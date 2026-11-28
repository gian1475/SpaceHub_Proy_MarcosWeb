package com.spacehub.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import com.spacehub.model.Reserva;

public record ReservaDTO(Long id, Long espacioId, String espacio, LocalDate fecha, LocalTime horaInicio,
        LocalTime horaFin, BigDecimal total, String estado) {
    public static ReservaDTO desde(Reserva r) {
        return new ReservaDTO(r.getId(), r.getServicio().getId(), r.getServicio().getNombre(), r.getFecha(),
                r.getHoraInicio(), r.getHoraFin(), r.getTotalDecimal(), r.getEstado());
    }
}

package com.spacehub.dto;

import java.math.BigDecimal;
import com.spacehub.model.Servicio;

public record EspacioDTO(Long id, String nombre, Long categoriaId, String categoria, String distrito,
        BigDecimal precioPorHora, String moneda, int capacidad, String estado, String descripcion) {
    public static EspacioDTO desde(Servicio s) {
        return new EspacioDTO(s.getId(), s.getNombre(), s.getCategoria().getId(), s.getCategoria().getNombre(),
                s.getDistrito(), s.getPrecioPorHoraDecimal(), "PEN", s.getCapacidad(), s.getEstado(),
                s.getDescripcionCorta());
    }
}

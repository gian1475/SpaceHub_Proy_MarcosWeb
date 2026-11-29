package com.spacehub.dto;

import com.spacehub.model.Servicio;
import java.math.BigDecimal;

public record EspacioDTO(
    Long id,
    String nombre,
    Long categoriaId,
    String categoria,
    String distrito,
    BigDecimal precioPorHora,
    String moneda,
    int capacidad,
    String estado,
    String descripcion
) {
    public static EspacioDTO desde(Servicio s) {
        return new EspacioDTO(
            s.getId(),
            s.getNombre(),
            s.getCategoria().getId(),
            s.getCategoria().getNombre(),
            s.getDistrito(),
            s.getPrecioPorHora(),
            "PEN",
            s.getCapacidad(),
            s.getEstado(),
            s.getDescripcionCorta()
        );
    }
}

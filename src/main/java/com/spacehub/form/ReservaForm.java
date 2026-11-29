package com.spacehub.form;

import com.spacehub.model.EstadoReserva;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/** Datos exclusivos de la edición administrativa. */
public class ReservaForm extends HorarioReservaForm {

    private Long id;

    @NotBlank
    @Pattern(regexp = EstadoReserva.PATRON, message = "Seleccione un estado válido.")
    private String estado = "Pendiente";

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getEstado() {
        return estado;
    }

    public void setEstado(String estado) {
        this.estado = estado;
    }
}

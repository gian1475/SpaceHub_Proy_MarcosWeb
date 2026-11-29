package com.spacehub.form;

import com.spacehub.model.HorarioReserva;
import jakarta.validation.constraints.*;
import java.time.*;
import org.springframework.format.annotation.DateTimeFormat;

public class HorarioReservaForm {

    @NotNull(message = "Seleccione una fecha.")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate fecha;

    @NotNull(message = "Seleccione la hora inicial.")
    @DateTimeFormat(iso = DateTimeFormat.ISO.TIME)
    private LocalTime horaInicio;

    @NotNull(message = "Seleccione la hora final.")
    @DateTimeFormat(iso = DateTimeFormat.ISO.TIME)
    private LocalTime horaFin;

    public LocalDate getFecha() {
        return fecha;
    }

    public void setFecha(LocalDate fecha) {
        this.fecha = fecha;
    }

    public LocalTime getHoraInicio() {
        return horaInicio;
    }

    public void setHoraInicio(LocalTime horaInicio) {
        this.horaInicio = horaInicio;
    }

    public LocalTime getHoraFin() {
        return horaFin;
    }

    public void setHoraFin(LocalTime horaFin) {
        this.horaFin = horaFin;
    }

    @AssertTrue(message = "La fecha debe estar entre los años 1000 y 9999.")
    public boolean isFechaCompatible() {
        return HorarioReserva.fechaCompatible(fecha);
    }

    @AssertTrue(message = "Seleccione horas y minutos, sin segundos ni fracciones.")
    public boolean isPrecisionHorarioValida() {
        return (
            HorarioReserva.precisionValida(horaInicio) && HorarioReserva.precisionValida(horaFin)
        );
    }

    @AssertTrue(message = "La reserva debe durar al menos una hora.")
    public boolean isDuracionValida() {
        return HorarioReserva.duracionValida(horaInicio, horaFin);
    }

    @AssertTrue(message = "La hora final debe ser posterior a la inicial.")
    public boolean isHorarioValido() {
        return HorarioReserva.ordenValido(horaInicio, horaFin);
    }
}

package com.spacehub.dto;

import com.spacehub.model.HorarioReserva;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;

/** Reúne los datos de la tabla de reservas para que la vista no dependa de las entidades. */
public class ReservaListadoDTO {

    private final Long id;
    private final String clienteNombre;
    private final String clienteCorreo;
    private final String espacioNombre;
    private final String categoriaNombre;
    private final LocalDate fecha;
    private final LocalTime horaInicio;
    private final LocalTime horaFin;
    private final BigDecimal total;
    private final String estado;

    /** Lo usa la consulta JPQL "select new ..." de ReservaRepository. */
    public ReservaListadoDTO(
        Long id,
        String clienteNombre,
        String clienteCorreo,
        String espacioNombre,
        String categoriaNombre,
        LocalDate fecha,
        LocalTime horaInicio,
        LocalTime horaFin,
        BigDecimal total,
        String estado
    ) {
        this.id = id;
        this.clienteNombre = clienteNombre;
        this.clienteCorreo = clienteCorreo;
        this.espacioNombre = espacioNombre;
        this.categoriaNombre = categoriaNombre;
        this.fecha = fecha;
        this.horaInicio = horaInicio;
        this.horaFin = horaFin;
        this.total = total;
        this.estado = estado;
    }

    public Long getId() {
        return id;
    }

    public String getClienteNombre() {
        return clienteNombre;
    }

    public String getClienteCorreo() {
        return clienteCorreo;
    }

    public String getEspacioNombre() {
        return espacioNombre;
    }

    public String getCategoriaNombre() {
        return categoriaNombre;
    }

    public LocalDate getFecha() {
        return fecha;
    }

    public LocalTime getHoraInicio() {
        return horaInicio;
    }

    public LocalTime getHoraFin() {
        return horaFin;
    }

    public BigDecimal getTotal() {
        return total;
    }

    public String getEstado() {
        return estado;
    }

    /** Duración legible, por ejemplo "2 h" o "1 h 30 min". */
    public String getDuracionTexto() {
        return HorarioReserva.duracionTexto(horaInicio, horaFin);
    }
}

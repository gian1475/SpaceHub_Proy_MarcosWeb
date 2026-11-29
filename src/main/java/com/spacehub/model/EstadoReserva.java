package com.spacehub.model;

/** Los textos se conservan para las vistas y los datos existentes. */
public enum EstadoReserva {
    PENDIENTE("Pendiente"),
    APROBADA("Aprobada"),
    RECHAZADA("Rechazada");

    public static final String PATRON = "Pendiente|Aprobada|Rechazada";
    private final String texto;

    EstadoReserva(String texto) {
        this.texto = texto;
    }

    public String texto() {
        return texto;
    }

    public static EstadoReserva desde(String texto) {
        for (var estado : values()) {
            if (estado.texto.equals(texto)) return estado;
        }
        throw new IllegalArgumentException("Estado de reserva no válido.");
    }
}

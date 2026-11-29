package com.spacehub.model;

public enum EstadoEspacio {
    DISPONIBLE("Disponible"),
    OCUPADO("Ocupado");

    public static final String PATRON = "Disponible|Ocupado";
    private final String texto;

    EstadoEspacio(String texto) {
        this.texto = texto;
    }

    public String texto() {
        return texto;
    }

    public static EstadoEspacio desde(String texto) {
        for (var estado : values()) {
            if (estado.texto.equals(texto)) return estado;
        }
        throw new IllegalArgumentException("Estado de espacio no válido.");
    }
}

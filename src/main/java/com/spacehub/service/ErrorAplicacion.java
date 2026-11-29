package com.spacehub.service;

/** Errores de los casos de uso, independientes del transporte HTTP. */
public class ErrorAplicacion extends RuntimeException {

    public enum Tipo {
        DATOS_INVALIDOS,
        NO_ENCONTRADO,
        SIN_PERMISO,
    }

    private final Tipo tipo;

    public ErrorAplicacion(Tipo tipo) {
        this(tipo, "El recurso o la operación no están disponibles.");
    }

    public ErrorAplicacion(Tipo tipo, String mensaje) {
        super(mensaje);
        this.tipo = tipo;
    }

    public Tipo getTipo() {
        return tipo;
    }
}

package com.spacehub.model;

public enum TipoRol {
    ADMIN,
    CLIENTE,
    PROPIETARIO;

    public static TipoRol desde(String nombre) {
        try {
            return valueOf(nombre == null ? "" : nombre);
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("Seleccione un rol válido.");
        }
    }
}

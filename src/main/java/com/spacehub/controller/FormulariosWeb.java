package com.spacehub.controller;

import org.springframework.beans.propertyeditors.StringTrimmerEditor;
import org.springframework.web.bind.WebDataBinder;

final class FormulariosWeb {

    private FormulariosWeb() {}

    static void configurarServicio(WebDataBinder binder) {
        binder.setAllowedFields(
            "id",
            "version",
            "nombre",
            "categoriaId",
            "distrito",
            "direccion",
            "referencia",
            "precioPorHora",
            "capacidad",
            "estado",
            "descripcionCorta",
            "descripcion",
            "imagenes",
            "comodidades"
        );
        binder.registerCustomEditor(String.class, new StringTrimmerEditor(false));
    }
}

package com.spacehub.service;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

/** Tamano comun de los listados web. */
public final class Paginacion {
    private Paginacion() {}
    public static PageRequest de(int pagina) {
        return PageRequest.of(Math.max(0, pagina), 20, Sort.by(Sort.Direction.DESC, "id"));
    }
}

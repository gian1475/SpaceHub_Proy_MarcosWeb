package com.spacehub.service;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

/** Tamano comun de los listados web. */
public final class Paginacion {

    private Paginacion() {}

    public static PageRequest de(int pagina) {
        return de(pagina, 20);
    }

    public static PageRequest de(int pagina, int tamano) {
        return PageRequest.of(
            Math.max(0, pagina),
            Math.max(1, Math.min(100, tamano)),
            Sort.by(Sort.Direction.DESC, "id")
        );
    }
}

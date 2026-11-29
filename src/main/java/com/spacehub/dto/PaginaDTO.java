package com.spacehub.dto;

import java.util.List;
import org.springframework.data.domain.Page;

/** Contrato estable de los listados REST. */
public record PaginaDTO<T>(
    List<T> contenido,
    int pagina,
    int tamano,
    long totalElementos,
    int totalPaginas
) {
    public static <T> PaginaDTO<T> desde(Page<T> resultado) {
        return new PaginaDTO<>(
            resultado.getContent(),
            resultado.getNumber(),
            resultado.getSize(),
            resultado.getTotalElements(),
            resultado.getTotalPages()
        );
    }
}

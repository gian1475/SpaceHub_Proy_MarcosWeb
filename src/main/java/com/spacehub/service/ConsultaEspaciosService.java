package com.spacehub.service;

import com.spacehub.model.Categoria;
import com.spacehub.model.Servicio;
import com.spacehub.repository.CategoriaRepository;
import com.spacehub.repository.ServicioRepository;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class ConsultaEspaciosService {

    private final CategoriaRepository categorias;
    private final ServicioRepository espacios;

    public ConsultaEspaciosService(CategoriaRepository categorias, ServicioRepository espacios) {
        this.categorias = categorias;
        this.espacios = espacios;
    }

    public Long categoriaPorNombre(String nombre) {
        if (nombre == null || nombre.isBlank() || "Todos".equalsIgnoreCase(nombre)) return null;
        return categorias
            .findByNombreIgnoreCase(nombre.trim())
            .map(Categoria::getId)
            .orElseThrow(() ->
                new ErrorAplicacion(ErrorAplicacion.Tipo.DATOS_INVALIDOS, "La categoría no existe.")
            );
    }

    public Filtros preparar(Long categoriaId, Long espacioId) {
        if (categoriaId != null && !categorias.existsById(categoriaId)) throw new ErrorAplicacion(
            ErrorAplicacion.Tipo.DATOS_INVALIDOS,
            "La categoría no existe."
        );
        List<Servicio> opciones =
            categoriaId == null
                ? List.of()
                : espacios.findByCategoriaIdOrderByNombreAsc(categoriaId);
        if (
            espacioId != null && opciones.stream().noneMatch(s -> s.getId().equals(espacioId))
        ) throw new ErrorAplicacion(
            ErrorAplicacion.Tipo.DATOS_INVALIDOS,
            "El espacio no pertenece a la categoría seleccionada."
        );
        return new Filtros(categorias.findAll(Sort.by("nombre")), opciones, categoriaId, espacioId);
    }

    public record Filtros(
        List<Categoria> categorias,
        List<Servicio> espaciosFiltro,
        Long categoriaId,
        Long espacioId
    ) {}

    public Page<Servicio> consultar(Long categoriaId, Long espacioId, int pagina) {
        return consultar(categoriaId, espacioId, pagina, "");
    }

    public Page<Servicio> consultar(Long categoriaId, Long espacioId, int pagina, String texto) {
        String limpio = texto == null ? "" : texto.trim().toLowerCase(java.util.Locale.ROOT);
        String patron = limpio.isEmpty()
            ? ""
            : "%" + limpio.replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
        return espacios.consultarCatalogo(categoriaId, espacioId, patron, Paginacion.de(pagina));
    }
}

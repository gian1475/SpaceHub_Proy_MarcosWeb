package com.spacehub.controller;

import com.spacehub.dto.CategoriaDTO;
import com.spacehub.dto.EspacioDTO;
import com.spacehub.service.ServicioService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Consulta autenticada con JWT: nunca serializa entidades ni datos de usuarios. */
@RestController
@RequestMapping({ "/api/v1", "/api" })
public class CatalogoApiController {

    private final ServicioService servicios;

    public CatalogoApiController(ServicioService servicios) {
        this.servicios = servicios;
    }

    @GetMapping("/categorias")
    public List<CategoriaDTO> categorias() {
        return servicios.categoriasApi();
    }

    @GetMapping({ "/espacios", "/servicios" })
    public com.spacehub.dto.PaginaDTO<EspacioDTO> espacios(
        @RequestParam(required = false) Long categoriaId,
        @RequestParam(defaultValue = "0") int pagina,
        @RequestParam(defaultValue = "20") int tamano
    ) {
        return servicios.espaciosApi(categoriaId, pagina, tamano);
    }

    @GetMapping("/espacios/{id}")
    public EspacioDTO espacio(@PathVariable Long id) {
        return servicios.espacioApi(id);
    }
}

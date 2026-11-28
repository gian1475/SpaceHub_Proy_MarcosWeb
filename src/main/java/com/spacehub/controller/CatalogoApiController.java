package com.spacehub.controller;

import com.spacehub.model.Servicio;
import com.spacehub.service.ServicioService;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** Consulta autenticada con JWT: nunca serializa entidades ni datos de usuarios. */
@RestController
@RequestMapping({"/api/v1", "/api"})
@Transactional(readOnly = true)
public class CatalogoApiController {
    private final ServicioService servicios;

    public CatalogoApiController(ServicioService servicios) {
        this.servicios = servicios;
    }

    public record CategoriaDTO(Long id, String nombre, String descripcion) {}

    public record EspacioDTO(Long id, String nombre, Long categoriaId, String categoria, String distrito,
            BigDecimal precioPorHora, String moneda, int capacidad, String estado, String descripcion) {
        static EspacioDTO desde(Servicio s) {
            return new EspacioDTO(s.getId(), s.getNombre(), s.getCategoria().getId(), s.getCategoria().getNombre(),
                    s.getDistrito(), s.getPrecioPorHoraDecimal(), "PEN", s.getCapacidad(), s.getEstado(),
                    s.getDescripcionCorta());
        }
    }

    @GetMapping("/categorias")
    public List<CategoriaDTO> categorias() {
        return servicios.listarCategorias().stream()
                .map(c -> new CategoriaDTO(c.getId(), c.getNombre(), c.getDescripcion()))
                .toList();
    }

    @GetMapping({"/espacios", "/servicios"})
    public List<EspacioDTO> espacios(@RequestParam(required = false) Long categoriaId) {
        if (categoriaId == null) {
            return servicios.listarTodos().stream().map(EspacioDTO::desde).toList();
        }
        if (!servicios.categoriaExiste(categoriaId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La categoría no existe.");
        }
        return servicios.listarPorCategoria(categoriaId).stream().map(EspacioDTO::desde).toList();
    }

    @GetMapping("/espacios/{id}")
    public EspacioDTO espacio(@PathVariable Long id) {
        return EspacioDTO.desde(servicios.buscarObligatorio(id));
    }
}

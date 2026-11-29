package com.spacehub.controller;

import com.spacehub.service.ConsultaEspaciosService;
import com.spacehub.service.ReservaService;
import com.spacehub.service.ServicioService;
import java.time.LocalDate;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class ServicioController {

    private final ServicioService servicioService;
    private final ConsultaEspaciosService consultas;

    public ServicioController(ServicioService servicioService, ConsultaEspaciosService consultas) {
        this.servicioService = servicioService;
        this.consultas = consultas;
    }

    /** Catálogo con filtro en cascada Categoría → Espacio. */
    @GetMapping("/servicios")
    public String servicios(
        @RequestParam(required = false) String categoria,
        @RequestParam(required = false) Long categoriaId,
        @RequestParam(required = false) Long espacioId,
        @RequestParam(defaultValue = "") String q,
        @RequestParam(defaultValue = "0") int pagina,
        Model model
    ) {
        if (categoriaId == null) {
            categoriaId = consultas.categoriaPorNombre(categoria);
        }
        var filtros = consultas.preparar(categoriaId, espacioId);
        model.addAttribute("categorias", filtros.categorias());
        model.addAttribute("espaciosFiltro", filtros.espaciosFiltro());
        model.addAttribute("categoriaId", filtros.categoriaId());
        model.addAttribute("espacioId", filtros.espacioId());
        model.addAttribute("q", q);
        var resultado = consultas.consultar(categoriaId, espacioId, pagina, q);
        model.addAttribute("pagina", resultado);
        model.addAttribute("servicios", resultado.getContent());
        return "servicios";
    }

    @GetMapping("/servicios/{id}")
    public String detalle(@PathVariable Long id, Model model) {
        model.addAttribute("servicio", servicioService.buscarObligatorio(id));
        model.addAttribute("fechaMinima", LocalDate.now(ReservaService.ZONA_LIMA));
        return "detalle";
    }
}

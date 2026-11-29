package com.spacehub.service;

import com.spacehub.dto.CategoriaDTO;
import com.spacehub.dto.EspacioDTO;
import com.spacehub.form.ServicioForm;
import com.spacehub.model.Categoria;
import com.spacehub.model.Servicio;
import com.spacehub.model.ServicioImagen;
import com.spacehub.model.ServicioIncluido;
import com.spacehub.model.Usuario;
import com.spacehub.repository.CategoriaRepository;
import com.spacehub.repository.ReservaRepository;
import com.spacehub.repository.ServicioRepository;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class ServicioService {

    private static final String ICONO_POR_DEFECTO = "bi-check";

    private final ServicioRepository servicioRepository;
    private final CategoriaRepository categoriaRepository;
    private final ReservaRepository reservas;

    public ServicioService(
        ServicioRepository servicioRepository,
        CategoriaRepository categoriaRepository,
        ReservaRepository reservas
    ) {
        this.servicioRepository = servicioRepository;
        this.categoriaRepository = categoriaRepository;
        this.reservas = reservas;
    }

    public List<CategoriaDTO> categoriasApi() {
        return listarCategorias()
            .stream()
            .map(c -> new CategoriaDTO(c.getId(), c.getNombre(), c.getDescripcion()))
            .toList();
    }

    public com.spacehub.dto.PaginaDTO<EspacioDTO> espaciosApi(
        Long categoriaId,
        int pagina,
        int tamano
    ) {
        if (categoriaId != null && !categoriaExiste(categoriaId)) {
            throw new IllegalArgumentException("La categoria no existe.");
        }
        return com.spacehub.dto.PaginaDTO.desde(
            servicioRepository
                .consultarCatalogo(categoriaId, null, "", Paginacion.de(pagina, tamano))
                .map(EspacioDTO::desde)
        );
    }

    public EspacioDTO espacioApi(Long id) {
        return EspacioDTO.desde(buscarObligatorio(id));
    }

    // ---------- Consultas ----------

    public Page<Servicio> listarPagina(int pagina) {
        return servicioRepository.findAll(Paginacion.de(pagina));
    }

    public Page<Servicio> listarPropios(Long id, int pagina) {
        return servicioRepository.findByPropietarioIdOrderByIdDesc(id, Paginacion.de(pagina));
    }

    public List<Servicio> listarTodos() {
        return servicioRepository.findAll(Sort.by("id"));
    }

    public List<Servicio> listarPorCategoria(Long categoriaId) {
        return servicioRepository.findByCategoriaIdOrderByIdAsc(categoriaId);
    }

    public List<Servicio> obtenerDestacados() {
        return servicioRepository.findTop3ByOrderByIdAsc();
    }

    public List<Categoria> listarCategorias() {
        return categoriaRepository.findAll(Sort.by("id"));
    }

    public boolean categoriaExiste(Long categoriaId) {
        return categoriaRepository.existsById(categoriaId);
    }

    public List<Servicio> listarPropios(Long propietarioId) {
        return servicioRepository.findByPropietarioIdOrderByIdDesc(propietarioId);
    }

    public Servicio buscarObligatorio(Long id) {
        return servicioRepository
            .findById(id)
            .orElseThrow(() ->
                new ErrorAplicacion(ErrorAplicacion.Tipo.NO_ENCONTRADO, "El espacio no existe.")
            );
    }

    /** Copia el espacio al formulario: imágenes y comodidades van una por línea. */
    public ServicioForm formulario(Long id) {
        Servicio s = buscarObligatorio(id);
        ServicioForm f = new ServicioForm();
        f.setId(s.getId());
        f.setVersion(s.getVersion());
        f.setNombre(s.getNombre());
        f.setCategoriaId(s.getCategoria().getId());
        f.setDistrito(s.getDistrito());
        f.setDireccion(s.getDireccion());
        f.setReferencia(s.getReferencia());
        f.setPrecioPorHora(s.getPrecioPorHora());
        f.setCapacidad(s.getCapacidad());
        f.setEstado(s.getEstado());
        f.setDescripcionCorta(s.getDescripcionCorta());
        f.setDescripcion(s.getDescripcion());
        f.setImagenes(String.join("\n", s.getImagenes()));
        f.setComodidades(
            s
                .getServicios()
                .stream()
                .map(
                    c ->
                        (c.getIcono() == null ? ICONO_POR_DEFECTO : c.getIcono()) +
                        "|" +
                        c.getTexto()
                )
                .collect(Collectors.joining("\n"))
        );
        return f;
    }

    // ---------- Operaciones ----------

    @Transactional
    public void guardar(ServicioForm form) {
        guardarDatos(form, null);
    }

    @Transactional
    public void guardarPropio(ServicioForm form, Usuario propietario) {
        if (form.getId() != null) {
            exigirPropietario(form.getId(), propietario.getId());
        }
        guardarDatos(form, propietario);
    }

    /** Responde 403 si el espacio no pertenece al propietario indicado. */
    public void exigirPropietario(Long id, Long propietarioId) {
        Usuario propietario = buscarObligatorio(id).getPropietario();
        if (propietario == null || !propietario.getId().equals(propietarioId)) {
            throw new ErrorAplicacion(ErrorAplicacion.Tipo.SIN_PERMISO);
        }
    }

    @Transactional
    public void eliminar(Long id) {
        Servicio servicio = buscarObligatorio(id);
        if (reservas.existsByServicioId(id)) {
            throw new IllegalArgumentException(
                "No se puede eliminar el espacio porque tiene reservas asociadas."
            );
        }
        servicioRepository.delete(servicio);
        servicioRepository.flush();
    }

    @Transactional
    public void eliminarPropio(Long id, Long propietarioId) {
        exigirPropietario(id, propietarioId);
        eliminar(id);
    }

    // ---------- Apoyo ----------

    private void guardarDatos(ServicioForm form, Usuario propietario) {
        if (!form.isImagenesValidas() || !form.isComodidadesValidas()) {
            throw new IllegalArgumentException("Revise las imágenes y comodidades.");
        }
        Categoria categoria = categoriaRepository
            .findById(form.getCategoriaId())
            .orElseThrow(() -> new IllegalArgumentException("Seleccione una categoría existente."));
        Servicio servicio = form.getId() == null ? new Servicio() : buscarObligatorio(form.getId());
        if (
            form.getId() != null &&
            (form.getVersion() == null || form.getVersion() != servicio.getVersion())
        ) {
            throw new OptimisticLockingFailureException(
                "El espacio cambió desde que abriste el formulario. Vuelve a abrirlo antes de guardar."
            );
        }
        if (form.getId() == null && propietario != null) {
            servicio.setPropietario(propietario);
        }
        copiarDatos(form, servicio, categoria);
        if (!servicio.getImagenes().equals(ServicioForm.lineas(form.getImagenes()))) {
            servicio.setImagenesPersistidas(crearImagenes(form.getImagenes()));
        }
        reemplazarComodidades(servicio, form.getComodidades());
        servicioRepository.saveAndFlush(servicio);
    }

    private static void copiarDatos(ServicioForm f, Servicio s, Categoria categoria) {
        s.setNombre(f.getNombre());
        s.setCategoria(categoria);
        s.setDistrito(f.getDistrito());
        s.setDireccion(f.getDireccion());
        s.setReferencia(f.getReferencia());
        s.setPrecioPorHora(f.getPrecioPorHora());
        s.setCapacidad(f.getCapacidad());
        s.setEstado(f.getEstado());
        s.setDescripcionCorta(f.getDescripcionCorta());
        s.setDescripcion(f.getDescripcion());
    }

    private static List<ServicioImagen> crearImagenes(String texto) {
        return ServicioForm.lineas(texto)
            .stream()
            .map(url -> {
                ServicioImagen imagen = new ServicioImagen();
                imagen.setUrl(url);
                return imagen;
            })
            .toList();
    }

    /** Cada línea tiene el formato icono|texto, por ejemplo bi-wifi|WiFi. */
    private static void reemplazarComodidades(Servicio servicio, String texto) {
        List<String> nuevas = ServicioForm.lineas(texto)
            .stream()
            .map(linea -> {
                String[] partes = linea.split("\\|", -1);
                return partes[0].trim() + "|" + partes[1].trim();
            })
            .toList();
        List<String> actuales = servicio
            .getServicios()
            .stream()
            .map(c -> c.getIcono() + "|" + c.getTexto())
            .toList();
        if (actuales.equals(nuevas)) return;
        servicio.getServicios().clear();
        for (String linea : nuevas) {
            String[] partes = linea.split("\\|", -1);
            ServicioIncluido incluido = new ServicioIncluido(partes[0].trim(), partes[1].trim());
            incluido.setServicio(servicio);
            servicio.getServicios().add(incluido);
        }
    }
}

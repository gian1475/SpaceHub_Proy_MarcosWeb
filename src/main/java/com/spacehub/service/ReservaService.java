package com.spacehub.service;

import com.spacehub.dto.ReservaDTO;
import com.spacehub.dto.ReservaListadoDTO;
import com.spacehub.form.ReservaForm;
import com.spacehub.model.EstadoEspacio;
import com.spacehub.model.EstadoReserva;
import com.spacehub.model.HorarioReserva;
import com.spacehub.model.Reserva;
import com.spacehub.model.Servicio;
import com.spacehub.model.Usuario;
import com.spacehub.repository.ReservaRepository;
import com.spacehub.repository.ServicioRepository;
import com.spacehub.repository.UsuarioRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityNotFoundException;
import jakarta.persistence.PersistenceContext;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class ReservaService {

    public static final ZoneId ZONA_LIMA = ZoneId.of("America/Lima");

    private static final String RECHAZADA = EstadoReserva.RECHAZADA.texto();
    private static final String DISPONIBLE = EstadoEspacio.DISPONIBLE.texto();
    /** Máximo que admite la columna DECIMAL(10,2) de MySQL. */
    private static final BigDecimal TOTAL_MAXIMO = new BigDecimal("99999999.99");
    private static final BigDecimal SEGUNDOS_POR_HORA = BigDecimal.valueOf(3600);

    private final ServicioRepository servicioRepository;
    private final ReservaRepository reservaRepository;
    private final UsuarioRepository usuarioRepository;

    @PersistenceContext
    private EntityManager entityManager;

    public ReservaService(
        ServicioRepository servicioRepository,
        ReservaRepository reservaRepository,
        UsuarioRepository usuarioRepository
    ) {
        this.servicioRepository = servicioRepository;
        this.reservaRepository = reservaRepository;
        this.usuarioRepository = usuarioRepository;
    }

    public com.spacehub.dto.PaginaDTO<ReservaDTO> reservasApi(
        Long usuarioId,
        int pagina,
        int tamano
    ) {
        return com.spacehub.dto.PaginaDTO.desde(
            reservaRepository
                .findByUsuarioIdOrderByIdDesc(usuarioId, Paginacion.de(pagina, tamano))
                .map(ReservaDTO::desde)
        );
    }

    @Transactional
    public ReservaDTO crearReservaApi(
        Long servicioId,
        Long usuarioId,
        LocalDate fecha,
        LocalTime inicio,
        LocalTime fin
    ) {
        return ReservaDTO.desde(crearReserva(servicioId, usuarioId, fecha, inicio, fin));
    }

    // ---------- Consultas ----------

    public Page<ReservaListadoDTO> consultarListado(Long categoriaId, Long espacioId, int pagina) {
        return reservaRepository.consultarListado(categoriaId, espacioId, Paginacion.de(pagina));
    }

    public List<ReservaListadoDTO> consultarListado(Long categoriaId, Long espacioId) {
        return reservaRepository.consultarListado(categoriaId, espacioId);
    }

    public Page<Reserva> listarDePropietario(Long id, int pagina) {
        return reservaRepository.findByServicioPropietarioIdOrderByIdDesc(
            id,
            Paginacion.de(pagina)
        );
    }

    public Page<Reserva> listarPorUsuario(Long id, int pagina) {
        return reservaRepository.findByUsuarioIdOrderByIdDesc(id, Paginacion.de(pagina));
    }

    public List<Reserva> listarRecientes() {
        return reservaRepository.findTop20ByOrderByIdDesc();
    }

    public List<Reserva> listarPorUsuario(Long usuarioId) {
        return reservaRepository.findByUsuarioIdOrderByIdDesc(usuarioId);
    }

    public Reserva buscar(Long id) {
        return reservaRepository
            .findById(id)
            .orElseThrow(() ->
                new ErrorAplicacion(ErrorAplicacion.Tipo.NO_ENCONTRADO, "La reserva no existe.")
            );
    }

    public ReservaForm formulario(Long id) {
        Reserva reserva = buscar(id);
        ReservaForm form = new ReservaForm();
        form.setId(reserva.getId());
        form.setFecha(reserva.getFecha());
        form.setHoraInicio(reserva.getHoraInicio());
        form.setHoraFin(reserva.getHoraFin());
        form.setEstado(reserva.getEstado());
        return form;
    }

    // ---------- Operaciones ----------

    /** Registra una solicitud Pendiente. Bloquea el espacio para que dos solicitudes no tomen el mismo horario. */
    @Transactional
    public Reserva crearReserva(
        Long servicioId,
        Long usuarioId,
        LocalDate fecha,
        LocalTime horaInicio,
        LocalTime horaFin
    ) {
        Servicio servicio = servicioRepository
            .bloquearPorId(servicioId)
            .orElseThrow(() -> new IllegalArgumentException("El espacio especificado no existe."));
        validarHorario(fecha, horaInicio, horaFin, true);
        if (!DISPONIBLE.equals(servicio.getEstado())) {
            throw new IllegalArgumentException(
                "El espacio no está disponible para nuevas reservas."
            );
        }
        validarCruce(servicioId, fecha, horaInicio, horaFin, null);
        Usuario usuario = usuarioRepository
            .findById(usuarioId)
            .orElseThrow(() ->
                new IllegalArgumentException("La cuenta ya no existe. Inicia sesión nuevamente.")
            );

        Reserva reserva = new Reserva(
            servicio,
            usuario,
            fecha,
            horaInicio,
            horaFin,
            calcularTotal(servicio.getPrecioPorHora(), horaInicio, horaFin)
        );
        return reservaRepository.saveAndFlush(reserva);
    }

    /** El administrador cambia fecha, horario y estado; el total se recalcula si cambió el horario. */
    @Transactional
    public void editar(ReservaForm form) {
        Reserva reserva = bloquearReserva(form.getId());
        boolean cambioHorario =
            !reserva.getFecha().equals(form.getFecha()) ||
            !reserva.getHoraInicio().equals(form.getHoraInicio()) ||
            !reserva.getHoraFin().equals(form.getHoraFin());
        validarHorario(form.getFecha(), form.getHoraInicio(), form.getHoraFin(), cambioHorario);
        validarEstado(form.getEstado());
        validarActivacion(
            reserva,
            form.getEstado(),
            form.getFecha(),
            form.getHoraInicio(),
            form.getHoraFin()
        );
        if (!RECHAZADA.equals(form.getEstado())) {
            if (cambioHorario && !DISPONIBLE.equals(reserva.getServicio().getEstado())) {
                throw new IllegalArgumentException("El espacio no está disponible.");
            }
            validarCruce(
                reserva.getServicio().getId(),
                form.getFecha(),
                form.getHoraInicio(),
                form.getHoraFin(),
                reserva.getId()
            );
        }
        if (cambioHorario) {
            reserva.setTotal(
                calcularTotal(
                    reserva.getServicio().getPrecioPorHora(),
                    form.getHoraInicio(),
                    form.getHoraFin()
                )
            );
        }
        reserva.setFecha(form.getFecha());
        reserva.setHoraInicio(form.getHoraInicio());
        reserva.setHoraFin(form.getHoraFin());
        reserva.setEstado(form.getEstado());
        reservaRepository.saveAndFlush(reserva);
    }

    @Transactional
    public void cambiarEstado(Long id, String estado) {
        aplicarEstado(bloquearReserva(id), estado);
    }

    private void aplicarEstado(Reserva reserva, String estado) {
        validarEstado(estado);
        validarActivacion(
            reserva,
            estado,
            reserva.getFecha(),
            reserva.getHoraInicio(),
            reserva.getHoraFin()
        );
        if (!RECHAZADA.equals(estado)) {
            validarCruce(
                reserva.getServicio().getId(),
                reserva.getFecha(),
                reserva.getHoraInicio(),
                reserva.getHoraFin(),
                reserva.getId()
            );
        }
        reserva.setEstado(estado);
        reservaRepository.saveAndFlush(reserva);
    }

    /** El propietario solo puede aprobar o rechazar solicitudes de sus propios espacios. */
    @Transactional
    public void cambiarEstadoPropio(Long id, String estado, Long propietarioId) {
        Reserva reserva = bloquearReserva(id);
        Usuario propietario = reserva.getServicio().getPropietario();
        if (propietario == null || !propietario.getId().equals(propietarioId)) {
            throw new ErrorAplicacion(ErrorAplicacion.Tipo.SIN_PERMISO);
        }
        aplicarEstado(reserva, estado);
    }

    @Transactional
    public void eliminar(Long id) {
        reservaRepository.delete(bloquearReserva(id));
        reservaRepository.flush();
    }

    // ---------- Indicadores del panel ----------

    public int obtenerTotalEspacios() {
        return Math.toIntExact(servicioRepository.count());
    }

    public int obtenerTotalReservas() {
        return Math.toIntExact(reservaRepository.count());
    }

    public long obtenerReservasPendientesCount() {
        return reservaRepository.countByEstadoIgnoreCase("Pendiente");
    }

    /** Suma las solicitudes vigentes (no rechazadas); no representa pagos recibidos. */
    public BigDecimal calcularIngresosTotales() {
        BigDecimal suma = reservaRepository.sumarTotalExcepto(RECHAZADA);
        return suma == null ? BigDecimal.ZERO : suma;
    }

    // ---------- Reglas de negocio ----------

    /** Bloquea el espacio de la reserva y la vuelve a leer, para trabajar con datos actualizados. */
    private Reserva bloquearReserva(Long id) {
        Reserva reserva = buscar(id);
        servicioRepository.bloquearPorId(reserva.getServicio().getId()).orElseThrow();
        try {
            entityManager.refresh(reserva);
        } catch (EntityNotFoundException ex) {
            throw new ErrorAplicacion(
                ErrorAplicacion.Tipo.NO_ENCONTRADO,
                "La reserva ya no existe."
            );
        }
        return reserva;
    }

    /** Total = precio por hora × duración, con BigDecimal para evitar errores de redondeo. */
    private BigDecimal calcularTotal(BigDecimal precio, LocalTime inicio, LocalTime fin) {
        BigDecimal segundos = BigDecimal.valueOf(Duration.between(inicio, fin).toSeconds());
        BigDecimal total = precio
            .multiply(segundos)
            .divide(SEGUNDOS_POR_HORA, 2, RoundingMode.HALF_UP);
        if (total.compareTo(TOTAL_MAXIMO) > 0) {
            throw new IllegalArgumentException(
                "El importe supera el máximo permitido. Reduce la duración de la reserva."
            );
        }
        return total;
    }

    private void validarHorario(
        LocalDate fecha,
        LocalTime inicio,
        LocalTime fin,
        boolean exigirFuturo
    ) {
        if (fecha == null || inicio == null || fin == null || !fin.isAfter(inicio)) {
            throw new IllegalArgumentException(
                "Seleccione una fecha y una hora final posterior a la inicial."
            );
        }
        if (!HorarioReserva.fechaCompatible(fecha)) {
            throw new IllegalArgumentException("La fecha debe estar entre los años 1000 y 9999.");
        }
        if (!HorarioReserva.precisionValida(inicio) || !HorarioReserva.precisionValida(fin)) {
            throw new IllegalArgumentException(
                "Seleccione horas y minutos, sin segundos ni fracciones."
            );
        }
        if (!HorarioReserva.duracionValida(inicio, fin)) {
            throw new IllegalArgumentException("La reserva debe durar al menos una hora.");
        }
        if (exigirFuturo && !fecha.atTime(inicio).isAfter(LocalDateTime.now(ZONA_LIMA))) {
            throw new IllegalArgumentException(
                "La reserva debe comenzar en una fecha y hora futuras."
            );
        }
    }

    private static void validarEstado(String estado) {
        EstadoReserva.desde(estado);
    }

    /** Solo las reservas Pendiente y Aprobada ocupan el horario del espacio. */
    private void validarCruce(
        Long servicioId,
        LocalDate fecha,
        LocalTime inicio,
        LocalTime fin,
        Long excluir
    ) {
        if (
            !reservaRepository
                .conflictos(
                    servicioId,
                    fecha,
                    inicio,
                    fin,
                    excluir,
                    org.springframework.data.domain.PageRequest.of(0, 1)
                )
                .isEmpty()
        ) {
            throw new IllegalArgumentException(
                "El espacio ya tiene una reserva pendiente o aprobada en ese horario."
            );
        }
    }

    /** Aprobar o reactivar una solicitud exige un horario futuro y un espacio disponible. */
    private void validarActivacion(
        Reserva reserva,
        String estado,
        LocalDate fecha,
        LocalTime inicio,
        LocalTime fin
    ) {
        if (estado.equals(reserva.getEstado()) || RECHAZADA.equals(estado)) {
            return;
        }
        validarHorario(fecha, inicio, fin, true);
        if (!DISPONIBLE.equals(reserva.getServicio().getEstado())) {
            throw new IllegalArgumentException(
                "El espacio no está disponible para aprobar o reactivar la reserva."
            );
        }
    }
}

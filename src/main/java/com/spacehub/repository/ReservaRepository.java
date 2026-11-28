package com.spacehub.repository;

import com.spacehub.dto.ReservaListadoDTO;
import com.spacehub.model.Reserva;
import jakarta.persistence.LockModeType;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ReservaRepository extends JpaRepository<Reserva, Long> {

    @EntityGraph(attributePaths = {"servicio", "usuario"})
    List<Reserva> findTop20ByOrderByIdDesc();

    /** Listado del administrador: une reservas, usuarios, servicios y categorías y arma el DTO. */
    String CONSULTA_LISTADO = """
        select new com.spacehub.dto.ReservaListadoDTO(
            r.id, concat(concat(u.nombres, ' '), u.apellidos), u.correo,
            s.nombre, c.nombre, r.fecha, r.horaInicio, r.horaFin, r.total, r.estado)
        from Reserva r join r.usuario u join r.servicio s join s.categoria c
        where (:categoriaId is null or c.id = :categoriaId)
          and (:espacioId is null or s.id = :espacioId)
        order by r.fecha desc, r.horaInicio desc, r.id desc
        """;

    @Query(CONSULTA_LISTADO)
    List<ReservaListadoDTO> consultarListado(@Param("categoriaId") Long categoriaId,
                                             @Param("espacioId") Long espacioId);

    @Query(CONSULTA_LISTADO)
    Page<ReservaListadoDTO> consultarListado(@Param("categoriaId") Long categoriaId,
            @Param("espacioId") Long espacioId, Pageable pageable);

    /** Reservas Pendiente o Aprobada del mismo espacio que se cruzan con el horario indicado. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        select r from Reserva r
        where r.servicio.id = :servicioId and r.fecha = :fecha
          and r.estado in ('Pendiente', 'Aprobada')
          and (:excluir is null or r.id <> :excluir)
          and r.horaInicio < :fin and r.horaFin > :inicio
        """)
    List<Reserva> conflictos(@Param("servicioId") Long servicioId, @Param("fecha") LocalDate fecha,
                             @Param("inicio") LocalTime inicio, @Param("fin") LocalTime fin,
                             @Param("excluir") Long excluir);

    /** Suma de r.total; devuelve null si no hay filas. */
    @Query("select sum(r.total) from Reserva r where upper(r.estado) <> upper(:estado)")
    BigDecimal sumarTotalExcepto(@Param("estado") String estado);

    @EntityGraph(attributePaths = {"servicio", "usuario"})
    Page<Reserva> findByServicioPropietarioIdOrderByIdDesc(Long propietarioId, Pageable pageable);

    @EntityGraph(attributePaths = {"servicio", "usuario"})
    Page<Reserva> findByUsuarioIdOrderByIdDesc(Long usuarioId, Pageable pageable);

    @EntityGraph(attributePaths = {"servicio", "usuario"})
    List<Reserva> findByServicioPropietarioIdOrderByIdDesc(Long propietarioId);

    @EntityGraph(attributePaths = {"servicio", "usuario"})
    List<Reserva> findByUsuarioIdOrderByIdDesc(Long usuarioId);

    long countByEstadoIgnoreCase(String estado);

    boolean existsByServicioId(Long servicioId);
}

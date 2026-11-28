package com.spacehub.repository;

import com.spacehub.model.Servicio;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ServicioRepository extends JpaRepository<Servicio, Long> {

    /** Catálogo con filtros opcionales por categoría y espacio (filtro en cascada). */
    @Query("""
        select s from Servicio s join fetch s.categoria c
        where (:categoriaId is null or c.id = :categoriaId)
          and (:espacioId is null or s.id = :espacioId)
        order by s.nombre
        """)
    List<Servicio> consultarCatalogo(@Param("categoriaId") Long categoriaId, @Param("espacioId") Long espacioId);

    /** Bloquea la fila del espacio mientras se crea o modifica una reserva. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Servicio s where s.id = :id")
    Optional<Servicio> bloquearPorId(@Param("id") Long id);

    List<Servicio> findByPropietarioIdOrderByIdDesc(Long propietarioId);

    List<Servicio> findByCategoriaIdOrderByNombreAsc(Long categoriaId);

    List<Servicio> findByCategoriaIdOrderByIdAsc(Long categoriaId);

    List<Servicio> findTop3ByOrderByIdAsc();

    boolean existsByCategoriaId(Long categoriaId);
}

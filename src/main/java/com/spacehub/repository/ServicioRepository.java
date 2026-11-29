package com.spacehub.repository;

import com.spacehub.model.Servicio;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ServicioRepository extends JpaRepository<Servicio, Long> {
    @Override
    @EntityGraph(attributePaths = "categoria")
    List<Servicio> findAll(Sort sort);

    @Override
    @EntityGraph(attributePaths = "categoria")
    Page<Servicio> findAll(Pageable pageable);

    @EntityGraph(attributePaths = "categoria")
    Page<Servicio> findByPropietarioIdOrderByIdDesc(Long propietarioId, Pageable pageable);


    /** Catálogo con filtros opcionales por categoría y espacio (filtro en cascada). */
    String CONSULTA_LISTADO = """
        select s from Servicio s join fetch s.categoria c
        where (:categoriaId is null or c.id = :categoriaId)
          and (:espacioId is null or s.id = :espacioId)
          and (:texto = '' or lower(s.nombre) like :texto escape '!'
               or lower(s.distrito) like :texto escape '!' or lower(c.nombre) like :texto escape '!')
        order by s.nombre
        """;

    @Query(CONSULTA_LISTADO)
    Page<Servicio> consultarCatalogo(@Param("categoriaId") Long categoriaId,
            @Param("espacioId") Long espacioId, @Param("texto") String texto, Pageable pageable);

    /** Bloquea la fila del espacio mientras se crea o modifica una reserva. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Servicio s where s.id = :id")
    Optional<Servicio> bloquearPorId(@Param("id") Long id);

    List<Servicio> findByPropietarioIdOrderByIdDesc(Long propietarioId);

    List<Servicio> findByCategoriaIdOrderByNombreAsc(Long categoriaId);

    @EntityGraph(attributePaths = "categoria")
    List<Servicio> findByCategoriaIdOrderByIdAsc(Long categoriaId);

    @EntityGraph(attributePaths = "categoria")
    List<Servicio> findTop3ByOrderByIdAsc();

    boolean existsByCategoriaId(Long categoriaId);
}

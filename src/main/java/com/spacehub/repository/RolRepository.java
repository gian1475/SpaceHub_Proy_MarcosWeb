package com.spacehub.repository;

import com.spacehub.model.Rol;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RolRepository extends JpaRepository<Rol, Long> {

    /** Bloqueo de fila usado para serializar los cambios de roles del administrador. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from Rol r where r.nombre = :nombre")
    Optional<Rol> bloquearPorNombre(@Param("nombre") String nombre);

    Optional<Rol> findByNombre(String nombre);
}

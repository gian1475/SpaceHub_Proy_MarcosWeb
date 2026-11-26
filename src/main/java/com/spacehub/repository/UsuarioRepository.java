package com.spacehub.repository;

import com.spacehub.model.Usuario;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {

    /** Carga el usuario junto con su rol en una sola consulta. */
    @EntityGraph(attributePaths = "rol")
    Optional<Usuario> findOneById(Long id);

    @EntityGraph(attributePaths = "rol")
    Optional<Usuario> findByCorreoIgnoreCase(String correo);

    boolean existsByCorreoIgnoreCase(String correo);
}

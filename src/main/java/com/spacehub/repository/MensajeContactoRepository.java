package com.spacehub.repository;

import com.spacehub.model.MensajeContacto;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MensajeContactoRepository extends JpaRepository<MensajeContacto, Long> {
    Page<MensajeContacto> findByAtendido(boolean atendido, Pageable pagina);
}

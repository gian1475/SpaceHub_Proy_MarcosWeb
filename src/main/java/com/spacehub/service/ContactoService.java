package com.spacehub.service;

import com.spacehub.form.ContactoForm;
import com.spacehub.model.MensajeContacto;
import com.spacehub.repository.MensajeContactoRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class ContactoService {

    private final MensajeContactoRepository mensajes;

    public ContactoService(MensajeContactoRepository mensajes) {
        this.mensajes = mensajes;
    }

    @Transactional
    public void guardar(ContactoForm form) {
        mensajes.saveAndFlush(
            new MensajeContacto(
                form.getNombre(),
                form.getCorreo(),
                form.getMotivo(),
                form.getMensaje(),
                java.time.LocalDateTime.now(ReservaService.ZONA_LIMA)
            )
        );
    }

    /** Bandeja paginada (20 por página), opcionalmente filtrada por atendido. */
    public Page<MensajeContacto> listar(Boolean atendido, int pagina) {
        Pageable pageable = PageRequest.of(
            Math.max(0, pagina),
            20,
            Sort.by(Sort.Direction.DESC, "id")
        );
        return atendido == null
            ? mensajes.findAll(pageable)
            : mensajes.findByAtendido(atendido, pageable);
    }

    @Transactional
    public void estado(Long id, boolean atendido) {
        MensajeContacto mensaje = mensajes
            .findById(id)
            .orElseThrow(() -> new ErrorAplicacion(ErrorAplicacion.Tipo.NO_ENCONTRADO));
        mensaje.setAtendido(atendido);
    }
}

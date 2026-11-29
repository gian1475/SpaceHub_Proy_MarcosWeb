package com.spacehub.service;

import com.spacehub.model.TipoRol;
import com.spacehub.model.Usuario;
import com.spacehub.repository.RolRepository;
import com.spacehub.repository.UsuarioRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class AdminUsuarioService {

    private static final int TAMANO_PAGINA = 20;

    private final UsuarioRepository usuarios;
    private final RolRepository roles;

    public AdminUsuarioService(UsuarioRepository usuarios, RolRepository roles) {
        this.usuarios = usuarios;
        this.roles = roles;
    }

    public Page<Usuario> listar(int pagina) {
        return usuarios.findAll(PageRequest.of(Math.max(0, pagina), TAMANO_PAGINA, Sort.by("id")));
    }

    /**
     * Cambia el rol y el estado de una cuenta. Si algo cambia, incrementa version_token:
     * la sesión web y los JWT anteriores de ese usuario dejan de ser válidos.
     */
    @Transactional
    public void actualizar(Long id, String rol, boolean activo, Long administradorId) {
        TipoRol.desde(rol);
        // Serializa los cambios para no dejar el sistema sin administradores por cambios simultáneos.
        roles.bloquearPorNombre("ADMIN").orElseThrow();
        exigirAdministradorActivo(administradorId);
        Usuario usuario = usuarios
            .findOneById(id)
            .orElseThrow(() -> new ErrorAplicacion(ErrorAplicacion.Tipo.NO_ENCONTRADO));
        if (id.equals(administradorId) && (!activo || !"ADMIN".equals(rol))) {
            throw new IllegalArgumentException(
                "No puedes desactivar tu propia cuenta ni quitarte el rol administrador."
            );
        }
        if (usuario.isActivo() == activo && usuario.getRol().getNombre().equals(rol)) {
            return;
        }
        usuario.setRol(
            roles
                .findByNombre(rol)
                .orElseThrow(() -> new IllegalArgumentException("El rol no está registrado."))
        );
        usuario.setActivo(activo);
        usuario.revocarTokens();
        usuarios.saveAndFlush(usuario);
    }

    private void exigirAdministradorActivo(Long administradorId) {
        Usuario actor = usuarios.findOneById(administradorId).orElseThrow();
        if (!actor.isActivo() || !"ADMIN".equals(actor.getRol().getNombre())) {
            throw new ErrorAplicacion(ErrorAplicacion.Tipo.SIN_PERMISO);
        }
    }
}

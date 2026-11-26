package com.spacehub.service;

import com.spacehub.model.Usuario;
import com.spacehub.repository.RolRepository;
import com.spacehub.repository.UsuarioRepository;
import java.util.Set;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional(readOnly = true)
public class AdminUsuarioService {
    private static final Set<String> ROLES = Set.of("ADMIN", "CLIENTE", "PROPIETARIO");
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
        if (!ROLES.contains(rol)) {
            throw new IllegalArgumentException("Seleccione un rol válido.");
        }
        // Serializa los cambios para no dejar el sistema sin administradores por cambios simultáneos.
        roles.bloquearPorNombre("ADMIN").orElseThrow();
        exigirAdministradorActivo(administradorId);
        Usuario usuario = usuarios.findOneById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (id.equals(administradorId) && (!activo || !"ADMIN".equals(rol))) {
            throw new IllegalArgumentException("No puedes desactivar tu propia cuenta ni quitarte el rol administrador.");
        }
        if (usuario.isActivo() == activo && usuario.getRol().getNombre().equals(rol)) {
            return;
        }
        usuario.setRol(roles.findByNombre(rol).orElseThrow(() -> new IllegalArgumentException("El rol no está registrado.")));
        usuario.setActivo(activo);
        usuario.revocarTokens();
        usuarios.saveAndFlush(usuario);
    }

    private void exigirAdministradorActivo(Long administradorId) {
        Usuario actor = usuarios.findOneById(administradorId).orElseThrow();
        if (!actor.isActivo() || !"ADMIN".equals(actor.getRol().getNombre())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
    }
}

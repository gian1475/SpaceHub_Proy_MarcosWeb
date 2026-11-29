package com.spacehub.service;

import com.spacehub.model.Rol;
import com.spacehub.model.Usuario;
import com.spacehub.repository.RolRepository;
import com.spacehub.repository.UsuarioRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Locale;
import java.util.Optional;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class UsuarioService {

    private final UsuarioRepository usuarioRepository;
    private final RolRepository rolRepository;

    @org.springframework.beans.factory.annotation.Value(
        "${spacehub.auth.allow-legacy-password:true}"
    )
    private boolean permitirClaveAntigua = true;

    private final BCryptPasswordEncoder encoder;

    public UsuarioService(
        UsuarioRepository usuarioRepository,
        RolRepository rolRepository,
        BCryptPasswordEncoder encoder
    ) {
        this.usuarioRepository = usuarioRepository;
        this.rolRepository = rolRepository;
        this.encoder = encoder;
    }

    /** Registra un CLIENTE o PROPIETARIO (nunca ADMIN) con la contraseña cifrada en BCrypt. */
    @Transactional
    public boolean registrarUsuario(
        String nombres,
        String apellidos,
        String correo,
        String telefono,
        String tipo,
        String password
    ) {
        if (correoExiste(correo)) {
            return false;
        }
        String nombreRol = "propietario".equalsIgnoreCase(tipo) ? "PROPIETARIO" : "CLIENTE";
        Rol rol = rolRepository
            .findByNombre(nombreRol)
            .orElseThrow(() ->
                new IllegalStateException("Faltan los roles iniciales. Ejecute el script de datos.")
            );
        usuarioRepository.save(
            new Usuario(
                null,
                nombres,
                apellidos,
                correo.trim().toLowerCase(Locale.ROOT),
                telefono,
                encoder.encode(password),
                rol
            )
        );
        return true;
    }

    public boolean correoExiste(String correo) {
        return correo != null && usuarioRepository.existsByCorreoIgnoreCase(correo.trim());
    }

    /** Devuelve el usuario si la cuenta está activa y la contraseña coincide con su hash BCrypt. */
    @Transactional
    public Optional<Usuario> validarLogin(String correo, String password) {
        if (correo == null || password == null) {
            return Optional.empty();
        }
        Optional<Usuario> encontrado = usuarioRepository.findByCorreoIgnoreCase(correo.trim());
        if (encontrado.isEmpty() || !encontrado.get().isActivo()) {
            return Optional.empty();
        }
        Usuario usuario = encontrado.get();
        if (usuario.getPassword().startsWith("$2")) {
            return encoder.matches(password, usuario.getPassword()) ? encontrado : Optional.empty();
        }
        return permitirClaveAntigua && migrarClavePlana(usuario, password)
            ? encontrado
            : Optional.empty();
    }

    /** Las cuentas antiguas con clave en texto plano pasan a BCrypt al iniciar sesión correctamente. */
    private boolean migrarClavePlana(Usuario usuario, String password) {
        boolean coincide = MessageDigest.isEqual(
            password.getBytes(StandardCharsets.UTF_8),
            usuario.getPassword().getBytes(StandardCharsets.UTF_8)
        );
        if (coincide) {
            usuario.setPassword(encoder.encode(password));
            usuarioRepository.save(usuario);
        }
        return coincide;
    }
}

package com.reuniones.salareserva.auth;

import com.reuniones.salareserva.auth.domain.Usuario;
import com.reuniones.salareserva.auth.domain.UsuarioRepository;
import com.reuniones.salareserva.auth.dto.CambioPasswordRequest;
import com.reuniones.salareserva.auth.dto.ResetPasswordRequest;
import com.reuniones.salareserva.auth.dto.UsuarioResponse;
import com.reuniones.salareserva.auth.seguridad.ControlAccesoLogin;
import com.reuniones.salareserva.shared.exception.RecursoNoEncontradoException;
import com.reuniones.salareserva.shared.exception.ReglaNegocioException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Gestión de usuarios: cambio/reseteo de contraseña y bloqueo/desbloqueo de cuentas. */
@Service
public class UsuarioService {

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final ControlAccesoLogin controlAcceso;

    public UsuarioService(UsuarioRepository usuarioRepository,
                          PasswordEncoder passwordEncoder,
                          ControlAccesoLogin controlAcceso) {
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
        this.controlAcceso = controlAcceso;
    }

    /** Lista los usuarios (solo ADMIN). */
    @Transactional(readOnly = true)
    public Page<UsuarioResponse> listar(Pageable pageable) {
        return usuarioRepository.findAll(pageable).map(UsuarioResponse::from);
    }

    /**
     * Cambio de contraseña por el propio usuario autenticado. Exige la contraseña
     * actual correcta y que la nueva sea distinta de la vigente.
     */
    @Transactional
    public void cambiarPasswordPropia(String username, CambioPasswordRequest request) {
        Usuario usuario = usuarioRepository.findByUsername(username)
                .orElseThrow(() -> new RecursoNoEncontradoException("usuario", username));

        if (!passwordEncoder.matches(request.passwordActual(), usuario.getPassword())) {
            throw new ReglaNegocioException("La contraseña actual no es correcta.");
        }
        if (passwordEncoder.matches(request.passwordNueva(), usuario.getPassword())) {
            throw new ReglaNegocioException("La nueva contraseña debe ser distinta de la actual.");
        }
        usuario.setPassword(passwordEncoder.encode(request.passwordNueva()));
        usuarioRepository.save(usuario);
    }

    /** Reseteo de contraseña por un ADMIN (sin pedir la contraseña actual). */
    @Transactional
    public void resetearPassword(Long id, ResetPasswordRequest request) {
        Usuario usuario = buscar(id);
        usuario.setPassword(passwordEncoder.encode(request.passwordNueva()));
        usuarioRepository.save(usuario);
    }

    /** Bloquea una cuenta: no podrá autenticarse hasta ser desbloqueada. */
    @Transactional
    public UsuarioResponse bloquear(Long id) {
        Usuario usuario = buscar(id);
        usuario.setActivo(false);
        Usuario guardado = usuarioRepository.save(usuario);
        controlAcceso.reiniciarUsuario(usuario.getUsername());
        return UsuarioResponse.from(guardado);
    }

    /** Desbloquea una cuenta y reinicia su conteo de intentos fallidos. */
    @Transactional
    public UsuarioResponse desbloquear(Long id) {
        Usuario usuario = buscar(id);
        usuario.setActivo(true);
        Usuario guardado = usuarioRepository.save(usuario);
        controlAcceso.reiniciarUsuario(usuario.getUsername());
        return UsuarioResponse.from(guardado);
    }

    private Usuario buscar(Long id) {
        return usuarioRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("usuario", id));
    }
}

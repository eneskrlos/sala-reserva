package com.reuniones.salareserva.auth;


import com.reuniones.salareserva.auth.domain.RolUsuario;
import com.reuniones.salareserva.auth.domain.Usuario;
import com.reuniones.salareserva.auth.domain.UsuarioRepository;
import com.reuniones.salareserva.auth.dto.AuthResponse;
import com.reuniones.salareserva.auth.dto.LoginRequest;
import com.reuniones.salareserva.auth.dto.RefreshRequest;
import com.reuniones.salareserva.auth.dto.RegisterRequest;
import com.reuniones.salareserva.auth.dto.UsuarioResponse;
import com.reuniones.salareserva.auth.jwt.JwtService;
import com.reuniones.salareserva.auth.seguridad.ControlAccesoLogin;
import com.reuniones.salareserva.auth.seguridad.SeguridadLoginProperties;
import com.reuniones.salareserva.shared.exception.CuentaBloqueadaException;
import com.reuniones.salareserva.shared.exception.RecursoNoEncontradoException;
import com.reuniones.salareserva.shared.exception.UsuarioYaExisteException;

import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Lógica de registro y autenticación de usuarios. */
@Service
public class AuthService {

    

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final RefreshTokenService refreshTokenService;
    private final ControlAccesoLogin controlAcceso;
    private final SeguridadLoginProperties seguridad;

    public AuthService(UsuarioRepository usuarioRepository,
                       PasswordEncoder passwordEncoder,
                       AuthenticationManager authenticationManager,
                       JwtService jwtService, RefreshTokenService refreshTokenService,
                       ControlAccesoLogin controlAcceso,
                       SeguridadLoginProperties seguridad
                    ) {
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.refreshTokenService = refreshTokenService;
        this.controlAcceso = controlAcceso;
        this.seguridad = seguridad;
    }

    /** Registra un nuevo usuario con rol USER. Lanza 409 si el username ya existe. */
    @Transactional
    public UsuarioResponse registrar(RegisterRequest request) {
        if (usuarioRepository.existsByUsername(request.username())) {
            throw new UsuarioYaExisteException(request.username());
        }
        Usuario usuario = Usuario.builder()
                .username(request.username())
                .password(passwordEncoder.encode(request.password()))
                .rol(RolUsuario.USER)
                .activo(true)
                .build();
        return UsuarioResponse.from(usuarioRepository.save(usuario));
    }

    /**
     * Valida las credenciales y devuelve un JWT, aplicando las protecciones del login:
     * <ol>
     *   <li>Rate limiting por usuario+IP: 429 si se superó el cupo de la ventana.</li>
     *   <li>Cuenta bloqueada (activo = false): 403.</li>
     *   <li>Credenciales inválidas: 401; cada fallo cuenta para el bloqueo automático,
     *       que desactiva la cuenta al llegar al máximo de intentos.</li>
     * </ol>
     * Un login correcto reinicia los contadores del usuario.
     *
     * <p>No es {@code @Transactional}: el guardado del bloqueo automático debe confirmarse
     * en su propia transacción aunque el método termine lanzando {@link CuentaBloqueadaException}.
     *
     * @param ip IP de origen de la petición (para el rate limiting por usuario+IP)
     */
    public AuthResponse login(LoginRequest request, String ip) {
        String username = request.username();
        controlAcceso.verificarLimite(username, ip);

        Usuario usuario = usuarioRepository.findByUsername(username).orElse(null);
        if (usuario != null && !Boolean.TRUE.equals(usuario.getActivo())) {
            throw new CuentaBloqueadaException(username);
        }

        try {
            authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(username, request.password()));
        } catch (AuthenticationException ex) {
            int consecutivos = controlAcceso.registrarFallo(username, ip);
            if (usuario != null && consecutivos >= seguridad.maxIntentos()) {
                usuario.setActivo(false);
                usuarioRepository.save(usuario);
                controlAcceso.reiniciarUsuario(username);
                throw new CuentaBloqueadaException(username);
            }
            throw ex;
        }

        controlAcceso.exito(username, ip);
        Usuario autenticado = usuario != null ? usuario
                : usuarioRepository.findByUsername(username)
                        .orElseThrow(() -> new RecursoNoEncontradoException("usuario", username));
        String token = jwtService.generarToken(username, autenticado.getRol());
        String refreshToken = refreshTokenService.crear(autenticado).token();
        return AuthResponse.bearer(token, jwtService.getExpirationMs(), refreshToken,
                autenticado.getUsername(), autenticado.getRol());
    }

    public AuthResponse refrescar(RefreshRequest req) {
        String username = refreshTokenService.validar(req.refreshToken()).username();
        Usuario usuario = usuarioRepository.findByUsername(username)
                .orElseThrow(() -> new RecursoNoEncontradoException("usuario", username));
        String token = jwtService.generarToken(username, usuario.getRol());
        return AuthResponse.bearer(token, jwtService.getExpirationMs(), req.refreshToken(),
                usuario.getUsername(), usuario.getRol());
    }
}

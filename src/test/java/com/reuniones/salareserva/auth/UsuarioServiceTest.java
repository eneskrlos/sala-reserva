package com.reuniones.salareserva.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.reuniones.salareserva.auth.domain.RolUsuario;
import com.reuniones.salareserva.auth.domain.Usuario;
import com.reuniones.salareserva.auth.domain.UsuarioRepository;
import com.reuniones.salareserva.auth.dto.CambioPasswordRequest;
import com.reuniones.salareserva.auth.dto.ResetPasswordRequest;
import com.reuniones.salareserva.auth.dto.UsuarioResponse;
import com.reuniones.salareserva.auth.seguridad.ControlAccesoLogin;
import com.reuniones.salareserva.shared.exception.RecursoNoEncontradoException;
import com.reuniones.salareserva.shared.exception.ReglaNegocioException;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

/** Pruebas unitarias de la gestión de usuarios (contraseña y bloqueo). */
@ExtendWith(MockitoExtension.class)
class UsuarioServiceTest {

    @Mock
    private UsuarioRepository usuarioRepository;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private ControlAccesoLogin controlAcceso;

    private UsuarioService usuarioService;

    @BeforeEach
    void setUp() {
        usuarioService = new UsuarioService(usuarioRepository, passwordEncoder, controlAcceso);
    }

    private Usuario usuario() {
        return Usuario.builder()
                .id(1L).username("juan").password("HASH_ACTUAL").rol(RolUsuario.USER).activo(true)
                .build();
    }

    @Test
    @DisplayName("Cambio de contraseña propia con la actual correcta -> guarda el nuevo hash")
    void cambioPasswordOk() {
        Usuario u = usuario();
        when(usuarioRepository.findByUsername("juan")).thenReturn(Optional.of(u));
        when(passwordEncoder.matches("clave-actual", "HASH_ACTUAL")).thenReturn(true);
        when(passwordEncoder.matches("clave-nueva", "HASH_ACTUAL")).thenReturn(false);
        when(passwordEncoder.encode("clave-nueva")).thenReturn("HASH_NUEVO");

        usuarioService.cambiarPasswordPropia("juan",
                new CambioPasswordRequest("clave-actual", "clave-nueva"));

        assertThat(u.getPassword()).isEqualTo("HASH_NUEVO");
        verify(usuarioRepository).save(u);
    }

    @Test
    @DisplayName("Cambio con la contraseña actual incorrecta -> 400 y no guarda")
    void cambioPasswordActualIncorrecta() {
        Usuario u = usuario();
        when(usuarioRepository.findByUsername("juan")).thenReturn(Optional.of(u));
        when(passwordEncoder.matches("mala", "HASH_ACTUAL")).thenReturn(false);

        assertThatThrownBy(() -> usuarioService.cambiarPasswordPropia("juan",
                new CambioPasswordRequest("mala", "clave-nueva")))
                .isInstanceOf(ReglaNegocioException.class);
        verify(usuarioRepository, never()).save(any());
    }

    @Test
    @DisplayName("Cambio con la nueva igual a la actual -> 400")
    void cambioPasswordNuevaIgualActual() {
        Usuario u = usuario();
        when(usuarioRepository.findByUsername("juan")).thenReturn(Optional.of(u));
        when(passwordEncoder.matches("clave-actual", "HASH_ACTUAL")).thenReturn(true);
        when(passwordEncoder.matches("clave-actual-otravez", "HASH_ACTUAL")).thenReturn(true);

        assertThatThrownBy(() -> usuarioService.cambiarPasswordPropia("juan",
                new CambioPasswordRequest("clave-actual", "clave-actual-otravez")))
                .isInstanceOf(ReglaNegocioException.class);
        verify(usuarioRepository, never()).save(any());
    }

    @Test
    @DisplayName("Cambio de contraseña de un usuario inexistente -> 404")
    void cambioPasswordUsuarioInexistente() {
        when(usuarioRepository.findByUsername("nadie")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> usuarioService.cambiarPasswordPropia("nadie",
                new CambioPasswordRequest("x", "clave-nueva")))
                .isInstanceOf(RecursoNoEncontradoException.class);
    }

    @Test
    @DisplayName("Reseteo por ADMIN -> guarda el nuevo hash sin pedir la actual")
    void resetPasswordOk() {
        Usuario u = usuario();
        when(usuarioRepository.findById(1L)).thenReturn(Optional.of(u));
        when(passwordEncoder.encode("nueva-admin")).thenReturn("HASH_ADMIN");

        usuarioService.resetearPassword(1L, new ResetPasswordRequest("nueva-admin"));

        assertThat(u.getPassword()).isEqualTo("HASH_ADMIN");
        verify(usuarioRepository).save(u);
    }

    @Test
    @DisplayName("Reseteo de un id inexistente -> 404")
    void resetPasswordInexistente() {
        when(usuarioRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> usuarioService.resetearPassword(99L,
                new ResetPasswordRequest("nueva-admin")))
                .isInstanceOf(RecursoNoEncontradoException.class);
    }

    @Test
    @DisplayName("Bloquear -> activo=false, guarda y reinicia los intentos del usuario")
    void bloquearOk() {
        Usuario u = usuario();
        when(usuarioRepository.findById(1L)).thenReturn(Optional.of(u));
        when(usuarioRepository.save(u)).thenReturn(u);

        UsuarioResponse resp = usuarioService.bloquear(1L);

        assertThat(resp.activo()).isFalse();
        assertThat(u.getActivo()).isFalse();
        verify(controlAcceso).reiniciarUsuario("juan");
    }

    @Test
    @DisplayName("Desbloquear -> activo=true, guarda y reinicia los intentos del usuario")
    void desbloquearOk() {
        Usuario u = usuario();
        u.setActivo(false);
        when(usuarioRepository.findById(1L)).thenReturn(Optional.of(u));
        when(usuarioRepository.save(u)).thenReturn(u);

        UsuarioResponse resp = usuarioService.desbloquear(1L);

        assertThat(resp.activo()).isTrue();
        assertThat(u.getActivo()).isTrue();
        verify(controlAcceso).reiniciarUsuario("juan");
    }

    @Test
    @DisplayName("Bloquear un id inexistente -> 404")
    void bloquearInexistente() {
        when(usuarioRepository.findById(77L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> usuarioService.bloquear(77L))
                .isInstanceOf(RecursoNoEncontradoException.class);
        verify(controlAcceso, never()).reiniciarUsuario(anyString());
    }
}

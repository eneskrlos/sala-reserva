package com.reuniones.salareserva.auth.seguridad;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.reuniones.salareserva.shared.exception.DemasiadosIntentosException;
import java.time.Duration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Pruebas unitarias del control de acceso en memoria (rate limiting + fallos consecutivos). */
class ControlAccesoLoginTest {

    private static final String IP = "10.0.0.1";

    private ControlAccesoLogin control;

    @BeforeEach
    void setUp() {
        // 3 intentos para el bloqueo, 3 para el rate limit, ventana de 15 min.
        control = new ControlAccesoLogin(
                new SeguridadLoginProperties(3, 3, Duration.ofMinutes(15)));
    }

    @Test
    @DisplayName("Sin fallos previos, verificarLimite no lanza")
    void sinFallosNoLanza() {
        assertThatCode(() -> control.verificarLimite("juan", IP)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("registrarFallo devuelve el conteo de fallos consecutivos del usuario")
    void conteoConsecutivoAscendente() {
        assertThat(control.registrarFallo("juan", IP)).isEqualTo(1);
        assertThat(control.registrarFallo("juan", IP)).isEqualTo(2);
        assertThat(control.registrarFallo("juan", IP)).isEqualTo(3);
    }

    @Test
    @DisplayName("Al alcanzar el límite de la ventana, verificarLimite lanza 429")
    void superarVentanaLanza429() {
        for (int i = 0; i < 3; i++) {
            control.registrarFallo("juan", IP);
        }
        assertThatThrownBy(() -> control.verificarLimite("juan", IP))
                .isInstanceOf(DemasiadosIntentosException.class);
    }

    @Test
    @DisplayName("El rate limit es por usuario+IP: otra IP no queda limitada")
    void rateLimitEsPorUsuarioEIp() {
        for (int i = 0; i < 3; i++) {
            control.registrarFallo("juan", IP);
        }
        assertThatCode(() -> control.verificarLimite("juan", "192.168.0.9"))
                .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("exito() reinicia el límite de esa combinación usuario+IP")
    void exitoReinicia() {
        for (int i = 0; i < 3; i++) {
            control.registrarFallo("juan", IP);
        }
        control.exito("juan", IP);
        assertThatCode(() -> control.verificarLimite("juan", IP)).doesNotThrowAnyException();
        assertThat(control.registrarFallo("juan", IP)).isEqualTo(1);
    }

    @Test
    @DisplayName("reiniciarUsuario() limpia solo el conteo consecutivo del usuario")
    void reiniciarUsuario() {
        control.registrarFallo("juan", IP);
        control.registrarFallo("juan", IP);
        control.reiniciarUsuario("juan");
        assertThat(control.registrarFallo("juan", IP)).isEqualTo(1);
    }
}

package com.reuniones.salareserva.auth.seguridad;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Parámetros de protección del login (prefijo {@code app.seguridad.login}).
 *
 * @param maxIntentos         intentos fallidos consecutivos por usuario antes del
 *                            bloqueo automático de la cuenta (activo = false)
 * @param rateLimitIntentos   intentos fallidos permitidos por (usuario + IP) dentro
 *                            de la ventana antes de responder 429
 * @param rateLimitVentana    duración de la ventana del rate limiting (ISO-8601)
 */
@ConfigurationProperties(prefix = "app.seguridad.login")
public record SeguridadLoginProperties(
        int maxIntentos,
        int rateLimitIntentos,
        Duration rateLimitVentana) {
}

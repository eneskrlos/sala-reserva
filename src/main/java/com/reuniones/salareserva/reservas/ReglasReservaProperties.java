package com.reuniones.salareserva.reservas;

import java.time.Duration;
import java.time.LocalTime;
import java.time.ZoneId;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Límites de negocio para las reservas (prefijo {@code app.reservas} en application.yml).
 *
 * <p>La ventana horaria se evalúa sobre la <b>hora local del offset enviado</b> en la petición
 * (no depende de una zona horaria del servidor).
 *
 * @param horaApertura    hora mínima permitida para el inicio (inclusive), p. ej. {@code 09:00}
 * @param horaCierre      hora máxima permitida para el fin (inclusive), p. ej. {@code 18:00}
 * @param duracionMaxima  duración máxima de una reserva (p. ej. {@code PT4H})
 * @param zonaHoraria     zona horaria por defecto del filtro por fecha cuando la petición no
 *                        envía {@code zona} (IANA zone id, p. ej. {@code America/Sao_Paulo})
 */
@ConfigurationProperties(prefix = "app.reservas")
public record ReglasReservaProperties(
        LocalTime horaApertura,
        LocalTime horaCierre,
        Duration duracionMaxima,
        String zonaHoraria) {

    /** Zona horaria por defecto ya resuelta a {@link ZoneId}. */
    public ZoneId zona() {
        return ZoneId.of(zonaHoraria);
    }
}

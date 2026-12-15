package com.reuniones.salareserva.auth.seguridad;

import com.reuniones.salareserva.shared.exception.DemasiadosIntentosException;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.stereotype.Component;

/**
 * Control de acceso al login, en memoria del proceso (apto para este monolito de
 * una sola instancia; en un despliegue multi-instancia se movería a Redis o similar).
 *
 * <p>Mantiene dos contadores complementarios, ambos basados en <b>intentos fallidos</b>
 * (un login correcto los reinicia):
 * <ul>
 *   <li><b>Rate limiting</b> por clave {@code usuario|ip} con ventana fija: al superar
 *       {@code rateLimitIntentos} dentro de {@code rateLimitVentana} se responde 429.</li>
 *   <li><b>Intentos consecutivos</b> por usuario (todas las IP): el servicio de auth lo
 *       usa para bloquear la cuenta automáticamente al llegar a {@code maxIntentos}.</li>
 * </ul>
 */
@Component
public class ControlAccesoLogin {

    /** Ventana fija de rate limiting: cuántos fallos y cuándo empezó a contarse. */
    private static final class Ventana {
        private final AtomicInteger fallos = new AtomicInteger(0);
        private volatile Instant inicio = Instant.now();
    }

    private final SeguridadLoginProperties propiedades;

    /** Fallos por (usuario|ip) dentro de la ventana, para el rate limiting (429). */
    private final ConcurrentHashMap<String, Ventana> ventanas = new ConcurrentHashMap<>();

    /** Fallos consecutivos por usuario, para el bloqueo automático de la cuenta. */
    private final ConcurrentHashMap<String, AtomicInteger> consecutivos = new ConcurrentHashMap<>();

    public ControlAccesoLogin(SeguridadLoginProperties propiedades) {
        this.propiedades = propiedades;
    }

    /**
     * Verifica, antes de evaluar credenciales, que la combinación usuario+IP no haya
     * agotado su cupo de intentos en la ventana vigente.
     *
     * @throws DemasiadosIntentosException (HTTP 429) si se superó el límite
     */
    public void verificarLimite(String username, String ip) {
        Ventana ventana = ventanas.get(clave(username, ip));
        if (ventana == null) {
            return;
        }
        Duration transcurrido = Duration.between(ventana.inicio, Instant.now());
        if (transcurrido.compareTo(propiedades.rateLimitVentana()) >= 0) {
            return; // ventana expirada: el próximo fallo arrancará una nueva
        }
        if (ventana.fallos.get() >= propiedades.rateLimitIntentos()) {
            long restante = propiedades.rateLimitVentana().minus(transcurrido).getSeconds();
            throw new DemasiadosIntentosException(Math.max(restante, 1));
        }
    }

    /**
     * Registra un intento fallido y devuelve el número de fallos consecutivos del
     * usuario (para que el servicio decida si corresponde el bloqueo automático).
     */
    public int registrarFallo(String username, String ip) {
        Ventana ventana = ventanas.computeIfAbsent(clave(username, ip), k -> new Ventana());
        if (Duration.between(ventana.inicio, Instant.now())
                .compareTo(propiedades.rateLimitVentana()) >= 0) {
            ventana.inicio = Instant.now();
            ventana.fallos.set(0);
        }
        ventana.fallos.incrementAndGet();

        return consecutivos
                .computeIfAbsent(username.toLowerCase(), k -> new AtomicInteger(0))
                .incrementAndGet();
    }

    /** Reinicia los contadores de un usuario tras un login correcto o un desbloqueo. */
    public void exito(String username, String ip) {
        ventanas.remove(clave(username, ip));
        consecutivos.remove(username.toLowerCase());
    }

    /** Reinicia únicamente el conteo de fallos consecutivos del usuario. */
    public void reiniciarUsuario(String username) {
        consecutivos.remove(username.toLowerCase());
    }

    /** Limpia todo el estado. Pensado para aislar pruebas. */
    public void reiniciarTodo() {
        ventanas.clear();
        consecutivos.clear();
    }

    private String clave(String username, String ip) {
        return username.toLowerCase() + "|" + ip;
    }
}

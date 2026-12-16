package com.reuniones.salareserva.shared.exception;

/**
 * Se lanza cuando se supera el límite de intentos de login para una combinación
 * de usuario e IP dentro de la ventana configurada (rate limiting). Resulta en
 * HTTP 429, con una cabecera {@code Retry-After} indicando los segundos a esperar.
 */
public class DemasiadosIntentosException extends RuntimeException {

    private final long retryAfterSegundos;

    public DemasiadosIntentosException(long retryAfterSegundos) {
        super("Demasiados intentos de inicio de sesión. Vuelva a intentarlo en "
                + retryAfterSegundos + " segundos.");
        this.retryAfterSegundos = retryAfterSegundos;
    }

    public long getRetryAfterSegundos() {
        return retryAfterSegundos;
    }
}

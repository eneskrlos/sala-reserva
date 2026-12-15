package com.reuniones.salareserva.shared.exception;

/**
 * Se lanza al intentar autenticarse con una cuenta bloqueada (activo = false),
 * ya sea por bloqueo manual de un ADMIN o automático por intentos fallidos.
 * Resulta en HTTP 403.
 */
public class CuentaBloqueadaException extends RuntimeException {

    public CuentaBloqueadaException(String username) {
        super("La cuenta '" + username + "' está bloqueada. Contacte a un administrador.");
    }
}

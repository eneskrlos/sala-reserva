package com.reuniones.salareserva.auth.dto;

import com.reuniones.salareserva.auth.domain.RolUsuario;

/** Respuesta del login: el token JWT, su metadata y la identidad del usuario autenticado. */
public record AuthResponse(String token, String tokenType,
                    long expiresInMs, String refreshToken,
                    String username, String rol) {

    public static AuthResponse bearer(String token, long expiresInMs, String refreshToken,
                    String username, RolUsuario rol) {
        return new AuthResponse(token, "Bearer", expiresInMs, refreshToken,
                username, rol != null ? rol.name() : null);
    }
}

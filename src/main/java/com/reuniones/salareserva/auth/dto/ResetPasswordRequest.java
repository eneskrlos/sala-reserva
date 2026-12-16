package com.reuniones.salareserva.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Datos para que un ADMIN restablezca la contraseña de otro usuario (sin la actual). */
public record ResetPasswordRequest(

        @NotBlank(message = "La nueva contraseña es obligatoria")
        @Size(min = 6, max = 72, message = "La contraseña debe tener entre 6 y 72 caracteres")
        String passwordNueva
) {
}

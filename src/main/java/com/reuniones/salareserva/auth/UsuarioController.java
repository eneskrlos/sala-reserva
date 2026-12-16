package com.reuniones.salareserva.auth;

import com.reuniones.salareserva.auth.dto.CambioPasswordRequest;
import com.reuniones.salareserva.auth.dto.ResetPasswordRequest;
import com.reuniones.salareserva.auth.dto.UsuarioResponse;
import com.reuniones.salareserva.shared.dto.PaginaResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.security.Principal;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Gestión de usuarios (requiere JWT).
 *
 * <p>El cambio de la propia contraseña está disponible para cualquier usuario
 * autenticado; el resto de operaciones (listar, resetear, bloquear/desbloquear)
 * son exclusivas de ADMIN (se refuerza en {@code SecurityConfig}).
 */
@RestController
@RequestMapping("/api/usuarios")
@Tag(name = "Usuarios", description = "Gestión de usuarios: contraseña y bloqueo")
@SecurityRequirement(name = "bearer-jwt")
public class UsuarioController {

    private final UsuarioService usuarioService;

    public UsuarioController(UsuarioService usuarioService) {
        this.usuarioService = usuarioService;
    }

    @GetMapping
    @Operation(summary = "Lista los usuarios (solo ADMIN)")
    public ResponseEntity<PaginaResponse<UsuarioResponse>> listar(
            @ParameterObject @PageableDefault(size = 20, sort = "username", direction = Sort.Direction.ASC)
            Pageable pageable) {
        return ResponseEntity.ok(PaginaResponse.from(usuarioService.listar(pageable)));
    }

    @PutMapping("/me/password")
    @Operation(summary = "Cambia la contraseña del usuario autenticado (exige la actual)")
    public ResponseEntity<Void> cambiarPasswordPropia(
            Principal principal,
            @Valid @RequestBody CambioPasswordRequest request) {
        usuarioService.cambiarPasswordPropia(principal.getName(), request);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/{id}/password")
    @Operation(summary = "Restablece la contraseña de un usuario (solo ADMIN)")
    public ResponseEntity<Void> resetearPassword(
            @PathVariable Long id,
            @Valid @RequestBody ResetPasswordRequest request) {
        usuarioService.resetearPassword(id, request);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/{id}/bloquear")
    @Operation(summary = "Bloquea un usuario (solo ADMIN)")
    public ResponseEntity<UsuarioResponse> bloquear(@PathVariable Long id) {
        return ResponseEntity.ok(usuarioService.bloquear(id));
    }

    @PutMapping("/{id}/desbloquear")
    @Operation(summary = "Desbloquea un usuario y reinicia sus intentos (solo ADMIN)")
    public ResponseEntity<UsuarioResponse> desbloquear(@PathVariable Long id) {
        return ResponseEntity.ok(usuarioService.desbloquear(id));
    }
}

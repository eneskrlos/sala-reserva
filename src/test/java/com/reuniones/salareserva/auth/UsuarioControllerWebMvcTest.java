package com.reuniones.salareserva.auth;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.reuniones.salareserva.auth.domain.RolUsuario;
import com.reuniones.salareserva.auth.dto.UsuarioResponse;
import com.reuniones.salareserva.auth.jwt.JwtService;
import com.reuniones.salareserva.auth.jwt.UsuarioDetailsService;
import com.reuniones.salareserva.shared.exception.RecursoNoEncontradoException;
import java.security.Principal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Pruebas de la capa web aislada de {@link UsuarioController} ({@code @WebMvcTest}),
 * con el servicio mockeado y los filtros de seguridad desactivados.
 */
@WebMvcTest(UsuarioController.class)
@AutoConfigureMockMvc(addFilters = false)
class UsuarioControllerWebMvcTest {

    private static final Principal JUAN = () -> "juan";

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private UsuarioService usuarioService;
    @MockBean
    private JwtService jwtService;
    @MockBean
    private UsuarioDetailsService usuarioDetailsService;

    @Test
    @DisplayName("PUT /me/password válido -> 204 y delega en el servicio con el usuario del principal")
    void cambioPasswordPropiaDevuelve204() throws Exception {
        mockMvc.perform(put("/api/usuarios/me/password")
                        .principal(JUAN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"passwordActual":"clave-actual","passwordNueva":"clave-nueva"}"""))
                .andExpect(status().isNoContent());

        verify(usuarioService).cambiarPasswordPropia(eq("juan"), any());
    }

    @Test
    @DisplayName("PUT /me/password con nueva demasiado corta -> 400 de validación")
    void cambioPasswordPropiaInvalidaDevuelve400() throws Exception {
        mockMvc.perform(put("/api/usuarios/me/password")
                        .principal(JUAN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"passwordActual":"clave-actual","passwordNueva":"123"}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.passwordNueva").exists());
    }

    @Test
    @DisplayName("PUT /{id}/password válido -> 204")
    void resetPasswordDevuelve204() throws Exception {
        mockMvc.perform(put("/api/usuarios/5/password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"passwordNueva\":\"nueva-clave\"}"))
                .andExpect(status().isNoContent());

        verify(usuarioService).resetearPassword(eq(5L), any());
    }

    @Test
    @DisplayName("PUT /{id}/bloquear -> 200 con activo=false")
    void bloquearDevuelve200() throws Exception {
        when(usuarioService.bloquear(5L))
                .thenReturn(new UsuarioResponse(5L, "juan", RolUsuario.USER, false));

        mockMvc.perform(put("/api/usuarios/5/bloquear"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activo").value(false));
    }

    @Test
    @DisplayName("PUT /{id}/bloquear de un id inexistente -> 404")
    void bloquearInexistenteDevuelve404() throws Exception {
        when(usuarioService.bloquear(99L)).thenThrow(new RecursoNoEncontradoException("usuario", 99L));

        mockMvc.perform(put("/api/usuarios/99/bloquear"))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("GET /api/usuarios -> 200 con la página de usuarios")
    void listarDevuelve200() throws Exception {
        when(usuarioService.listar(any())).thenReturn(new PageImpl<>(
                java.util.List.of(new UsuarioResponse(1L, "admin", RolUsuario.ADMIN, true)),
                PageRequest.of(0, 20), 1));

        mockMvc.perform(get("/api/usuarios"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contenido[0].username").value("admin"))
                .andExpect(jsonPath("$.totalElementos").value(1));
    }
}

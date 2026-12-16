package com.reuniones.salareserva.salas;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.reuniones.salareserva.auth.jwt.JwtService;
import com.reuniones.salareserva.auth.jwt.UsuarioDetailsService;
import com.reuniones.salareserva.salas.dto.SalaResponse;
import com.reuniones.salareserva.shared.exception.SalaYaExisteException;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Pruebas de la <b>capa web aislada</b> de {@link SalaController} ({@code @WebMvcTest}): validación,
 * serialización y mapeo de excepciones a HTTP, con el servicio mockeado y los filtros de seguridad
 * desactivados (la autorización por rol se cubre en los tests de integración).
 */
@WebMvcTest(SalaController.class)
@AutoConfigureMockMvc(addFilters = false)
class SalaControllerWebMvcTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private SalaService salaService;

    @MockBean
    private JwtService jwtService;

    @MockBean
    private UsuarioDetailsService usuarioDetailsService;

    @Test
    @DisplayName("POST válido -> 201 con la sala creada")
    void crearDevuelve201() throws Exception {
        when(salaService.crear(any())).thenReturn(new SalaResponse(1L, "Sala Norte", "Piso 1", 8, true));

        mockMvc.perform(post("/api/salas")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"Sala Norte","ubicacion":"Piso 1","capacidad":8}"""))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.nombre").value("Sala Norte"));
    }

    @Test
    @DisplayName("POST con nombre en blanco -> 400 de validación")
    void crearNombreEnBlancoDevuelve400() throws Exception {
        mockMvc.perform(post("/api/salas")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.nombre").exists());
    }

    @Test
    @DisplayName("POST con capacidad no positiva -> 400 de validación")
    void crearCapacidadInvalidaDevuelve400() throws Exception {
        mockMvc.perform(post("/api/salas")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Sala X\",\"capacidad\":0}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.capacidad").exists());
    }

    @Test
    @DisplayName("POST con nombre duplicado (servicio lanza SalaYaExisteException) -> 409")
    void crearDuplicadaDevuelve409() throws Exception {
        when(salaService.crear(any())).thenThrow(new SalaYaExisteException("Sala Norte"));

        mockMvc.perform(post("/api/salas")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Sala Norte\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("GET -> 200 con la lista de salas")
    void listarDevuelve200() throws Exception {
        when(salaService.listar()).thenReturn(List.of(
                new SalaResponse(1L, "Sala A", null, null, true),
                new SalaResponse(2L, "Sala B", null, null, true)));

        mockMvc.perform(get("/api/salas"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].nombre").value("Sala A"));
    }
}

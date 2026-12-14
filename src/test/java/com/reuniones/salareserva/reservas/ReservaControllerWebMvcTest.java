package com.reuniones.salareserva.reservas;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.reuniones.salareserva.auth.jwt.JwtService;
import com.reuniones.salareserva.auth.jwt.UsuarioDetailsService;
import com.reuniones.salareserva.reservas.dto.ReservaResponse;
import com.reuniones.salareserva.shared.exception.RecursoNoEncontradoException;
import com.reuniones.salareserva.shared.exception.ReglaNegocioException;
import com.reuniones.salareserva.shared.exception.SolapeReservaException;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Pruebas de la <b>capa web aislada</b> de {@link ReservaController} ({@code @WebMvcTest}):
 * verifican validación de entrada, serialización y el mapeo de excepciones a códigos HTTP vía
 * {@code GlobalExceptionHandler}, con el servicio mockeado. Los filtros de seguridad se desactivan
 * ({@code addFilters = false}) porque aquí se prueba la capa web, no la autenticación (cubierta en
 * los tests de integración).
 */
@WebMvcTest(ReservaController.class)
@AutoConfigureMockMvc(addFilters = false)
class ReservaControllerWebMvcTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private ReservaService reservaService;

    // Dependencias del JwtAuthenticationFilter (bean de tipo Filter cargado por el slice web).
    @MockBean
    private JwtService jwtService;

    @MockBean
    private UsuarioDetailsService usuarioDetailsService;

    private ReservaResponse ejemplo() {
        OffsetDateTime inicio = OffsetDateTime.of(2027, 1, 10, 10, 0, 0, 0, ZoneOffset.UTC);
        return new ReservaResponse(1L, 1L, "Sala A", "Ana", inicio, inicio.plusHours(1), "ACTIVA");
    }

    private String bodyValido() {
        return """
                {"salaId":1,"responsable":"Ana","inicio":"2027-01-10T10:00:00Z","fin":"2027-01-10T11:00:00Z"}""";
    }

    @Test
    @DisplayName("POST válido -> 201 y cuerpo con estado ACTIVA")
    void crearDevuelve201() throws Exception {
        when(reservaService.crear(any())).thenReturn(ejemplo());

        mockMvc.perform(post("/api/reservas")
                        .contentType(MediaType.APPLICATION_JSON).content(bodyValido()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.estado").value("ACTIVA"));
    }

    @Test
    @DisplayName("POST con cuerpo vacío -> 400 con detalle por campo")
    void crearInvalidoDevuelve400() throws Exception {
        mockMvc.perform(post("/api/reservas")
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.salaId").exists())
                .andExpect(jsonPath("$.errores.responsable").exists())
                .andExpect(jsonPath("$.errores.inicio").exists())
                .andExpect(jsonPath("$.errores.fin").exists());
    }

    @Test
    @DisplayName("POST con solape (servicio lanza SolapeReservaException) -> 409")
    void crearSolapeDevuelve409() throws Exception {
        when(reservaService.crear(any())).thenThrow(new SolapeReservaException());

        mockMvc.perform(post("/api/reservas")
                        .contentType(MediaType.APPLICATION_JSON).content(bodyValido()))
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("POST con sala inexistente -> 404")
    void crearSalaInexistenteDevuelve404() throws Exception {
        when(reservaService.crear(any())).thenThrow(new RecursoNoEncontradoException("Sala", 1L));

        mockMvc.perform(post("/api/reservas")
                        .contentType(MediaType.APPLICATION_JSON).content(bodyValido()))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("POST que incumple una regla de negocio -> 400")
    void crearReglaNegocioDevuelve400() throws Exception {
        when(reservaService.crear(any()))
                .thenThrow(new ReglaNegocioException("No se pueden crear reservas en el pasado"));

        mockMvc.perform(post("/api/reservas")
                        .contentType(MediaType.APPLICATION_JSON).content(bodyValido()))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("GET -> 200 con la estructura paginada")
    void listarDevuelvePaginaResponse() throws Exception {
        Page<ReservaResponse> pagina = new PageImpl<>(List.of(ejemplo()));
        when(reservaService.listar(any(), any(), any(), any())).thenReturn(pagina);

        mockMvc.perform(get("/api/reservas"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contenido[0].estado").value("ACTIVA"))
                .andExpect(jsonPath("$.totalElementos").value(1));
    }

    @Test
    @DisplayName("GET con zona inválida (servicio lanza ReglaNegocioException) -> 400")
    void listarZonaInvalidaDevuelve400() throws Exception {
        when(reservaService.listar(any(), any(), eq("Bad/Zone"), any()))
                .thenThrow(new ReglaNegocioException("Zona horaria inválida: Bad/Zone"));

        mockMvc.perform(get("/api/reservas").param("zona", "Bad/Zone"))
                .andExpect(status().isBadRequest());
    }
}

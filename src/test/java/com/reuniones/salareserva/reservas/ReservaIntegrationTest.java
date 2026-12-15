package com.reuniones.salareserva.reservas;

import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Prueba de integración de punta a punta (MockMvc) sobre un PostgreSQL real (Testcontainers),
 * con las migraciones Flyway aplicadas y el usuario semilla "admin".
 */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class ReservaIntegrationTest {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    /** Fecha futura (franja 10:00–11:00 UTC, dentro del horario permitido y sin chocar con "pasado"). */
    private final String fecha = LocalDate.now().plusDays(7).toString();

    /** Inicia sesión como admin (usuario semilla) y devuelve el header Authorization. */
    private String tokenAdmin() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"admin","password":"admin123"}"""))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
        return "Bearer " + body.get("token").asText();
    }

    private long crearSala(String auth, String nombre) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/salas")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"" + nombre + "\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    private String reservaJson(long salaId, String responsable, String inicio, String fin) {
        return """
                {"salaId":%d,"responsable":"%s","inicio":"%s","fin":"%s"}"""
                .formatted(salaId, responsable, inicio, fin);
    }

    @Test
    @DisplayName("Flujo completo: crear sala, crear reserva, solape 409, listar y cancelar")
    void flujoCompleto() throws Exception {
        String auth = tokenAdmin();
        long salaId = crearSala(auth, "Integración Flujo");

        // Crear reserva -> 201
        MvcResult creada = mockMvc.perform(post("/api/reservas")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reservaJson(salaId, "Ana",
                                fecha + "T10:00:00Z", fecha + "T11:00:00Z")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.estado").value("ACTIVA"))
                .andReturn();
        long reservaId = objectMapper.readTree(creada.getResponse().getContentAsString())
                .get("id").asLong();

        // Reserva solapada misma sala -> 409
        mockMvc.perform(post("/api/reservas")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reservaJson(salaId, "Beto",
                                fecha + "T10:30:00Z", fecha + "T11:30:00Z")))
                .andExpect(status().isConflict());

        // Listar (público) filtrando por sala -> contiene al menos 1
        mockMvc.perform(get("/api/reservas").param("salaId", String.valueOf(salaId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElementos").value(greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.contenido[0].salaId").value((int) salaId));

        // Cancelar (borrado lógico) -> 204
        mockMvc.perform(delete("/api/reservas/{id}", reservaId)
                        .header("Authorization", auth))
                .andExpect(status().isNoContent());

        // Tras cancelar, el mismo horario queda libre -> 201
        mockMvc.perform(post("/api/reservas")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reservaJson(salaId, "Caro",
                                fecha + "T10:00:00Z", fecha + "T11:00:00Z")))
                .andExpect(status().isCreated());
    }

    @Test
    @DisplayName("Crear una reserva en el pasado devuelve 400")
    void crearReservaEnPasadoDevuelve400() throws Exception {
        String auth = tokenAdmin();
        long salaId = crearSala(auth, "Integración Pasado");
        String ayer = LocalDate.now().minusDays(1).toString();

        mockMvc.perform(post("/api/reservas")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reservaJson(salaId, "Ana",
                                ayer + "T10:00:00Z", ayer + "T11:00:00Z")))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("El filtro por fecha respeta la zona horaria: 17:00Z cae en distinto día según la zona")
    void filtroPorFechaUsaLaZonaHoraria() throws Exception {
        String auth = tokenAdmin();
        long salaId = crearSala(auth, "Integración Zona");
        String dia = LocalDate.now().plusDays(10).toString();
        String diaSiguiente = LocalDate.now().plusDays(11).toString();

        // Reserva 17:00–18:00 UTC (dentro del horario permitido en el offset enviado).
        // En Asia/Tokyo (UTC+9) ese instante cae en la madrugada del DÍA SIGUIENTE.
        mockMvc.perform(post("/api/reservas")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reservaJson(salaId, "Zoe",
                                dia + "T17:00:00Z", dia + "T18:00:00Z")))
                .andExpect(status().isCreated());

        // Mismo día, zona UTC -> la reserva aparece.
        mockMvc.perform(get("/api/reservas")
                        .param("salaId", String.valueOf(salaId))
                        .param("fecha", dia)
                        .param("zona", "UTC"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElementos").value(1));

        // Mismo día, zona Asia/Tokyo -> no aparece (allí ya es el día siguiente).
        mockMvc.perform(get("/api/reservas")
                        .param("salaId", String.valueOf(salaId))
                        .param("fecha", dia)
                        .param("zona", "Asia/Tokyo"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElementos").value(0));

        // Día siguiente en Asia/Tokyo -> sí aparece.
        mockMvc.perform(get("/api/reservas")
                        .param("salaId", String.valueOf(salaId))
                        .param("fecha", diaSiguiente)
                        .param("zona", "Asia/Tokyo"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElementos").value(1));
    }

    @Test
    @DisplayName("Una zona horaria inválida en el filtro devuelve 400")
    void filtroConZonaInvalidaDevuelve400() throws Exception {
        mockMvc.perform(get("/api/reservas")
                        .param("fecha", LocalDate.now().toString())
                        .param("zona", "Zona/Inexistente"))
                .andExpect(status().isBadRequest());
    }

    private long crearReserva(String auth, long salaId, String responsable, String dia) throws Exception {
        MvcResult r = mockMvc.perform(post("/api/reservas")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reservaJson(salaId, responsable, dia + "T10:00:00Z", dia + "T11:00:00Z")))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(r.getResponse().getContentAsString()).get("id").asLong();
    }

    @Test
    @DisplayName("Filtros adicionales: responsable (contiene), estado, rango de fechas y orden")
    void filtrosAdicionales() throws Exception {
        String auth = tokenAdmin();
        long salaId = crearSala(auth, "Integración Filtros");
        String d1 = LocalDate.now().plusDays(20).toString();
        String d2 = LocalDate.now().plusDays(21).toString();
        String d3 = LocalDate.now().plusDays(22).toString();

        crearReserva(auth, salaId, "Ana", d1);
        crearReserva(auth, salaId, "Beto", d2);
        long idCancelada = crearReserva(auth, salaId, "Ana María", d3);
        mockMvc.perform(delete("/api/reservas/{id}", idCancelada).header("Authorization", auth))
                .andExpect(status().isNoContent());

        // responsable "ana" (contiene, case-insensitive) -> Ana y Ana María
        mockMvc.perform(get("/api/reservas").param("salaId", String.valueOf(salaId)).param("responsable", "ana"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElementos").value(2));

        // estado CANCELADA -> solo la cancelada
        mockMvc.perform(get("/api/reservas").param("salaId", String.valueOf(salaId)).param("estado", "CANCELADA"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElementos").value(1))
                .andExpect(jsonPath("$.contenido[0].responsable").value("Ana María"));

        // rango [d1, d2] -> Ana y Beto (la de d3 queda fuera)
        mockMvc.perform(get("/api/reservas")
                        .param("salaId", String.valueOf(salaId)).param("desde", d1).param("hasta", d2))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElementos").value(2));

        // orden por responsable asc -> "Ana" primero
        mockMvc.perform(get("/api/reservas")
                        .param("salaId", String.valueOf(salaId)).param("sort", "responsable,asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contenido[0].responsable").value("Ana"));
    }

    @Test
    @DisplayName("Filtrar por un estado inválido devuelve 400")
    void filtroEstadoInvalidoDevuelve400() throws Exception {
        mockMvc.perform(get("/api/reservas").param("estado", "PENDIENTE"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Ordenar por un campo no permitido devuelve 400")
    void ordenNoPermitidoDevuelve400() throws Exception {
        mockMvc.perform(get("/api/reservas").param("sort", "password,asc"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Crear sala sin token devuelve 401")
    void crearSalaSinTokenDevuelve401() throws Exception {
        mockMvc.perform(post("/api/salas")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"No autorizada\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Listar reservas es público (200 sin token)")
    void listarReservasEsPublico() throws Exception {
        mockMvc.perform(get("/api/reservas"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contenido").isArray());
    }

    @Test
    @DisplayName("Crear reserva con datos inválidos devuelve 400")
    void crearReservaInvalidaDevuelve400() throws Exception {
        String auth = tokenAdmin();
        mockMvc.perform(post("/api/reservas")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"responsable\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores").exists());
    }
}

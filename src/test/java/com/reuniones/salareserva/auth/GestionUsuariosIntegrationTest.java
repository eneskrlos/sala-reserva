package com.reuniones.salareserva.auth;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.reuniones.salareserva.auth.seguridad.ControlAccesoLogin;
import org.junit.jupiter.api.BeforeEach;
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
 * Pruebas de integración de la gestión de usuarios (Task 13): cambio de contraseña,
 * bloqueo manual, bloqueo automático por intentos y rate limiting del login.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class GestionUsuariosIntegrationTest {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private ControlAccesoLogin controlAcceso;

    @BeforeEach
    void limpiarContadores() {
        // Aísla cada prueba del estado en memoria dejado por las anteriores.
        controlAcceso.reiniciarTodo();
    }

    // ---- Helpers --------------------------------------------------------

    private long registrar(String username, String password) throws Exception {
        MvcResult r = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo(username, password)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(r.getResponse().getContentAsString()).get("id").asLong();
    }

    private String token(String username, String password) throws Exception {
        MvcResult r = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo(username, password)))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(r.getResponse().getContentAsString()).get("token").asText();
    }

    private int estadoLogin(String username, String password) throws Exception {
        return mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo(username, password)))
                .andReturn().getResponse().getStatus();
    }

    private String cuerpo(String username, String password) {
        return "{\"username\":\"%s\",\"password\":\"%s\"}".formatted(username, password);
    }

    // ---- Tests ----------------------------------------------------------

    @Test
    @DisplayName("El usuario cambia su contraseña y puede loguearse con la nueva, no con la vieja")
    void cambioDePasswordPropia() throws Exception {
        registrar("cambia", "claveVieja1");
        String token = token("cambia", "claveVieja1");

        mockMvc.perform(put("/api/usuarios/me/password")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"passwordActual":"claveVieja1","passwordNueva":"claveNueva9"}"""))
                .andExpect(status().isNoContent());

        org.junit.jupiter.api.Assertions.assertEquals(401, estadoLogin("cambia", "claveVieja1"));
        org.junit.jupiter.api.Assertions.assertEquals(200, estadoLogin("cambia", "claveNueva9"));
    }

    @Test
    @DisplayName("Cambio con la contraseña actual incorrecta -> 400")
    void cambioDePasswordConActualIncorrecta() throws Exception {
        registrar("cambia2", "claveVieja1");
        String token = token("cambia2", "claveVieja1");

        mockMvc.perform(put("/api/usuarios/me/password")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"passwordActual":"noEsLaActual","passwordNueva":"claveNueva9"}"""))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("ADMIN bloquea un usuario -> login 403; lo desbloquea -> login 200")
    void bloqueoYDesbloqueoManualPorAdmin() throws Exception {
        long id = registrar("bloqueame", "claveValida1");
        String admin = token("admin", "admin123");

        mockMvc.perform(put("/api/usuarios/" + id + "/bloquear")
                        .header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activo").value(false));

        org.junit.jupiter.api.Assertions.assertEquals(403, estadoLogin("bloqueame", "claveValida1"));

        mockMvc.perform(put("/api/usuarios/" + id + "/desbloquear")
                        .header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activo").value(true));

        org.junit.jupiter.api.Assertions.assertEquals(200, estadoLogin("bloqueame", "claveValida1"));
    }

    @Test
    @DisplayName("Un USER no puede bloquear usuarios (403)")
    void usuarioNoAdminNoPuedeBloquear() throws Exception {
        long id = registrar("victima", "claveValida1");
        registrar("curioso", "claveValida1");
        String token = token("curioso", "claveValida1");

        mockMvc.perform(put("/api/usuarios/" + id + "/bloquear")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Rate limiting: tras agotar los intentos de la ventana el login responde 429")
    void rateLimitingDevuelve429() throws Exception {
        // Usuario inexistente: no dispara bloqueo de cuenta, solo el rate limiting por IP.
        for (int i = 0; i < 5; i++) {
            org.junit.jupiter.api.Assertions.assertEquals(401, estadoLogin("fantasma", "x"));
        }
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo("fantasma", "x")))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.retryAfterSegundos").exists());
    }

    @Test
    @DisplayName("Bloqueo automático: al 5º fallo la cuenta queda bloqueada (403) y activo=false")
    void bloqueoAutomaticoTrasMaxIntentos() throws Exception {
        long id = registrar("lockme", "claveValida1");

        for (int i = 0; i < 4; i++) {
            org.junit.jupiter.api.Assertions.assertEquals(401, estadoLogin("lockme", "mala"));
        }
        // El 5º intento fallido alcanza el máximo y bloquea la cuenta.
        org.junit.jupiter.api.Assertions.assertEquals(403, estadoLogin("lockme", "mala"));

        // El ADMIN observa la cuenta bloqueada en el listado.
        String admin = token("admin", "admin123");
        MvcResult r = mockMvc.perform(get("/api/usuarios?size=200")
                        .header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode contenido = objectMapper.readTree(r.getResponse().getContentAsString())
                .get("contenido");
        boolean bloqueado = false;
        for (JsonNode u : contenido) {
            if (u.get("id").asLong() == id) {
                bloqueado = !u.get("activo").asBoolean();
            }
        }
        org.junit.jupiter.api.Assertions.assertTrue(bloqueado, "lockme debería estar activo=false");
    }
}

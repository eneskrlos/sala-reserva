package com.reuniones.salareserva.auth;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;   // ✅ Jupiter

import org.junit.jupiter.api.DisplayName;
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

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

@SpringBootTest 
@AutoConfigureMockMvc 
@Testcontainers 
class AuthMejorasIntegrationTest {
    
    @Container 
    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private JsonNode login(String username, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                         .content("{\"username\":\"%s\",\"password\":\"%s\"}".formatted(username, password)))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString());         
    }

    private void registrar(String username, String password) throws Exception {
        this.mockMvc.perform(post("/api/auth/register")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"username\":\"%s\",\"password\":\"%s\"}".formatted(username, password)))
            .andExpect(status().isCreated());
    }

    @Test 
    @DisplayName("Un USER autenticado no puede crear salas (403)")
    void usuarioNoPuedeCrearSala() throws Exception {
        
        registrar("usuario_rol", "clave12345");

        String token = login("usuario_rol", "clave12345")
                .get("token").asText();
        mockMvc.perform(post("/api/salas")
            .header("Authorization", "Bearer " + token)
            .contentType(MediaType.APPLICATION_JSON)    
            .content("{\"nombre\":\"Sala Prohibida\"}"))
            .andExpect(status().isForbidden());
    }

    @Test 
    @DisplayName("Con un refresh token válido se obtiene un nuevo access token utilizable")
    void refreshDevuelveAccessTokenValidado() throws Exception {
        JsonNode loginBody =login("admin", "admin123");
        String refreshToken = loginBody.get("refreshToken").asText();

        MvcResult r = mockMvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"%s\"}".formatted(refreshToken)))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.token").isNotEmpty())
                        .andReturn();
        String nuevoToken = objectMapper.readTree(r.getResponse().getContentAsString())
                .get("token").asText();
        
        mockMvc.perform(post("/api/salas")
                .header("Authorization","Bearer " + nuevoToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"nombre\":\"Sala Tras Refresh\"}"))
                .andExpect((status().isCreated()));        
    }

    @Test
    @DisplayName("Un refresh token inexistente devuelve 400 (no 500)")
    void refreshInvalidoDevuelve400() throws Exception {
        mockMvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"no-existe-123\"}"))
                .andExpect(status().isBadRequest());
    }

}

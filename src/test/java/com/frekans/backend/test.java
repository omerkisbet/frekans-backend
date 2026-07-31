package com.frekans.backend;

import com.frekans.backend.sos.repository.SosMessageRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Testcontainers
@SpringBootTest
@AutoConfigureMockMvc
class SosMessageApiIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres =
            new PostgreSQLContainer("postgres:17-alpine");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private SosMessageRepository repository;

    @BeforeEach
    void cleanDatabase() {
        repository.deleteAll();
    }

    @Test
    void shouldCreateSosAndPreventDuplicateMessage() throws Exception {
        String requestBody = """
                {
                  "messageId": "550e8400-e29b-41d4-a716-446655440001",
                  "originDeviceId": "TEST-DEVICE-001",
                  "type": "TRAPPED",
                  "latitude": 41.2867,
                  "longitude": 36.3300,
                  "peopleCount": 2,
                  "batteryLevel": 74,
                  "createdAt": "2026-07-31T18:30:00Z"
                }
                """;

        // İlk gönderim yeni kayıt oluşturur.
        mockMvc.perform(post("/api/sos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.messageId")
                        .value("550e8400-e29b-41d4-a716-446655440001"))
                .andExpect(jsonPath("$.originDeviceId")
                        .value("TEST-DEVICE-001"))
                .andExpect(jsonPath("$.type")
                        .value("TRAPPED"));

        assertThat(repository.count()).isEqualTo(1);

        // Aynı messageId ikinci kez gönderildiğinde yeni kayıt oluşmaz.
        mockMvc.perform(post("/api/sos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.messageId")
                        .value("550e8400-e29b-41d4-a716-446655440001"));

        assertThat(repository.count()).isEqualTo(1);

        // Liste endpoint'i yalnızca bir kayıt döndürür.
        mockMvc.perform(get("/api/sos"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void shouldRejectInvalidBatteryLevel() throws Exception {
        String invalidRequestBody = """
                {
                  "messageId": "660e8400-e29b-41d4-a716-446655440001",
                  "originDeviceId": "TEST-DEVICE-002",
                  "type": "MEDICAL",
                  "latitude": 41.2867,
                  "longitude": 36.3300,
                  "peopleCount": 1,
                  "batteryLevel": 150,
                  "createdAt": "2026-07-31T18:35:00Z"
                }
                """;

        mockMvc.perform(post("/api/sos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidRequestBody))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.batteryLevel")
                        .exists());

        assertThat(repository.count()).isZero();
    }
}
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
import static org.hamcrest.Matchers.containsInAnyOrder;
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
    void shouldCreateSosAndKeepSingleRowForDuplicateMessageId() throws Exception {
        String messageId = "550e8400-e29b-41d4-a716-446655440001";

        String firstRequest = """
                {
                  "messageId": "%s",
                  "originDeviceId": "TEST-DEVICE-001",
                  "type": "TRAPPED",
                  "latitude": 41.2867,
                  "longitude": 36.3300,
                  "peopleCount": 2,
                  "batteryLevel": 74,
                  "createdAt": "2026-09-09T06:30:00Z"
                }
                """.formatted(messageId);

        mockMvc.perform(post("/api/sos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(firstRequest))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.messageId").value(messageId))
                .andExpect(jsonPath("$.originDeviceId").value("TEST-DEVICE-001"))
                .andExpect(jsonPath("$.type").value("TRAPPED"))
                .andExpect(jsonPath("$.batteryLevel").value(74));

        assertThat(repository.count()).isEqualTo(1);

        // Same messageId, deliberately different payload. Idempotency must preserve the first row.
        String duplicateRequest = """
                {
                  "messageId": "%s",
                  "originDeviceId": "DIFFERENT-DEVICE",
                  "type": "FIRE",
                  "latitude": 40.0000,
                  "longitude": 35.0000,
                  "peopleCount": 9,
                  "batteryLevel": 10,
                  "createdAt": "2026-09-09T06:31:00Z"
                }
                """.formatted(messageId);

        mockMvc.perform(post("/api/sos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(duplicateRequest))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.messageId").value(messageId))
                .andExpect(jsonPath("$.originDeviceId").value("TEST-DEVICE-001"))
                .andExpect(jsonPath("$.type").value("TRAPPED"))
                .andExpect(jsonPath("$.batteryLevel").value(74));

        assertThat(repository.count()).isEqualTo(1);

        mockMvc.perform(get("/api/sos"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void shouldRejectOutOfRangeValuesAndNotPersistAnything() throws Exception {
        String tooLongNote = "A".repeat(161);

        String invalidRequest = """
                {
                  "messageId": "660e8400-e29b-41d4-a716-446655440001",
                  "originDeviceId": "   ",
                  "type": "MEDICAL",
                  "latitude": 90.1,
                  "longitude": -180.1,
                  "peopleCount": 0,
                  "batteryLevel": 101,
                  "note": "%s",
                  "createdAt": "2026-09-09T06:35:00Z"
                }
                """.formatted(tooLongNote);

        mockMvc.perform(post("/api/sos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidRequest))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.originDeviceId").exists())
                .andExpect(jsonPath("$.validationErrors.latitude").exists())
                .andExpect(jsonPath("$.validationErrors.longitude").exists())
                .andExpect(jsonPath("$.validationErrors.peopleCount").exists())
                .andExpect(jsonPath("$.validationErrors.batteryLevel").exists())
                .andExpect(jsonPath("$.validationErrors.note").exists());

        assertThat(repository.count()).isZero();
    }

    @Test
    void shouldRejectMissingRequiredFields() throws Exception {
        String invalidRequest = """
                {
                  "latitude": 41.2867,
                  "longitude": 36.3300
                }
                """;

        mockMvc.perform(post("/api/sos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidRequest))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.messageId").exists())
                .andExpect(jsonPath("$.validationErrors.originDeviceId").exists())
                .andExpect(jsonPath("$.validationErrors.type").exists())
                .andExpect(jsonPath("$.validationErrors.peopleCount").exists())
                .andExpect(jsonPath("$.validationErrors.batteryLevel").exists())
                .andExpect(jsonPath("$.validationErrors.createdAt").exists());

        assertThat(repository.count()).isZero();
    }

    @Test
    void shouldReturnNeutralDiagnosticsWhenDatabaseIsEmpty() throws Exception {
        mockMvc.perform(get("/api/sos/diagnostics"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total_messages").value(0))
                .andExpect(jsonPath("$.average_battery").isEmpty())
                .andExpect(jsonPath("$.minimum_battery").isEmpty())
                .andExpect(jsonPath("$.maximum_battery").isEmpty())
                .andExpect(jsonPath("$.minimum_created").isEmpty())
                .andExpect(jsonPath("$.maximum_created").isEmpty())
                .andExpect(jsonPath("$.types").isArray())
                .andExpect(jsonPath("$.types").isEmpty());
    }

    @Test
    void shouldCalculateDiagnosticsFromPersistedMessages() throws Exception {
        createSos(
                "770e8400-e29b-41d4-a716-446655440001",
                "DEVICE-A",
                "TRAPPED",
                20,
                "2026-09-09T06:00:00Z"
        );

        createSos(
                "880e8400-e29b-41d4-a716-446655440001",
                "DEVICE-B",
                "MEDICAL",
                80,
                "2026-09-09T07:00:00Z"
        );

        createSos(
                "990e8400-e29b-41d4-a716-446655440001",
                "DEVICE-C",
                "TRAPPED",
                50,
                "2026-09-09T08:00:00Z"
        );

        mockMvc.perform(get("/api/sos/diagnostics"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total_messages").value(3))
                .andExpect(jsonPath("$.average_battery").value(50.0))
                .andExpect(jsonPath("$.minimum_battery").value(20))
                .andExpect(jsonPath("$.maximum_battery").value(80))
                .andExpect(jsonPath("$.minimum_created").value("2026-09-09T06:00:00Z"))
                .andExpect(jsonPath("$.maximum_created").value("2026-09-09T08:00:00Z"))
                .andExpect(jsonPath("$.types", containsInAnyOrder("TRAPPED", "MEDICAL")));
    }

    private void createSos(
            String messageId,
            String deviceId,
            String type,
            int batteryLevel,
            String createdAt
    ) throws Exception {
        String request = """
                {
                  "messageId": "%s",
                  "originDeviceId": "%s",
                  "type": "%s",
                  "peopleCount": 1,
                  "batteryLevel": %d,
                  "createdAt": "%s"
                }
                """.formatted(messageId, deviceId, type, batteryLevel, createdAt);

        mockMvc.perform(post("/api/sos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isCreated());
    }

}

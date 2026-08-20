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

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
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
    void shouldCreateSosWithCoordinates() throws Exception {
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

        mockMvc.perform(post("/api/sos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.messageId")
                        .value("550e8400-e29b-41d4-a716-446655440001"))
                .andExpect(jsonPath("$.originDeviceId")
                        .value("TEST-DEVICE-001"))
                .andExpect(jsonPath("$.type")
                        .value("TRAPPED"))
                .andExpect(jsonPath("$.latitude").value(41.2867))
                .andExpect(jsonPath("$.longitude").value(36.3300));

        assertThat(repository.count()).isEqualTo(1);
        var savedMessage = repository.findByMessageId(
                UUID.fromString("550e8400-e29b-41d4-a716-446655440001")
        ).orElseThrow();

        assertThat(savedMessage.getLatitude()).isEqualTo(41.2867);
        assertThat(savedMessage.getLongitude()).isEqualTo(36.3300);
        assertThat(savedMessage.getProvinceCode()).isEqualTo((short) 55);
    }

    @Test
    void shouldCreateLocationlessSosWithNullCoordinates() throws Exception {
        String requestBody = """
                {
                  "messageId": "710e8400-e29b-41d4-a716-446655440001",
                  "originDeviceId": "LOCATIONLESS-DEVICE-001",
                  "type": "MEDICAL",
                  "latitude": null,
                  "longitude": null,
                  "peopleCount": 3,
                  "batteryLevel": 61,
                  "createdAt": "2026-08-20T10:00:00Z"
                }
                """;

        mockMvc.perform(post("/api/sos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.messageId")
                        .value("710e8400-e29b-41d4-a716-446655440001"))
                .andExpect(jsonPath("$.latitude").value(nullValue()))
                .andExpect(jsonPath("$.longitude").value(nullValue()));

        var savedMessage = repository.findByMessageId(
                UUID.fromString("710e8400-e29b-41d4-a716-446655440001")
        ).orElseThrow();

        assertThat(savedMessage.getLatitude()).isNull();
        assertThat(savedMessage.getLongitude()).isNull();
        assertThat(savedMessage.getProvinceCode()).isNull();
    }

    @Test
    void shouldCreateLocationlessSosWhenCoordinatesAreOmitted() throws Exception {
        String requestBody = """
                {
                  "messageId": "720e8400-e29b-41d4-a716-446655440001",
                  "originDeviceId": "LOCATIONLESS-DEVICE-002",
                  "type": "TRAPPED",
                  "peopleCount": 1,
                  "batteryLevel": 48,
                  "createdAt": "2026-08-20T10:05:00Z"
                }
                """;

        mockMvc.perform(post("/api/sos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.latitude").value(nullValue()))
                .andExpect(jsonPath("$.longitude").value(nullValue()));

        var savedMessage = repository.findByMessageId(
                UUID.fromString("720e8400-e29b-41d4-a716-446655440001")
        ).orElseThrow();

        assertThat(savedMessage.getLatitude()).isNull();
        assertThat(savedMessage.getLongitude()).isNull();
        assertThat(savedMessage.getProvinceCode()).isNull();
    }

    @Test
    void shouldAcceptSosWithOnlyOneCoordinate() throws Exception {
        String latitudeOnlyRequest = """
                {
                  "messageId": "730e8400-e29b-41d4-a716-446655440001",
                  "originDeviceId": "PARTIAL-LOCATION-001",
                  "type": "OTHER",
                  "latitude": 39.9334,
                  "peopleCount": 1,
                  "batteryLevel": 52,
                  "createdAt": "2026-08-20T10:10:00Z"
                }
                """;

        String longitudeOnlyRequest = """
                {
                  "messageId": "740e8400-e29b-41d4-a716-446655440001",
                  "originDeviceId": "PARTIAL-LOCATION-002",
                  "type": "OTHER",
                  "longitude": 32.8597,
                  "peopleCount": 1,
                  "batteryLevel": 51,
                  "createdAt": "2026-08-20T10:11:00Z"
                }
                """;

        mockMvc.perform(post("/api/sos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(latitudeOnlyRequest))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.latitude").value(39.9334))
                .andExpect(jsonPath("$.longitude").value(nullValue()));

        mockMvc.perform(post("/api/sos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(longitudeOnlyRequest))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.latitude").value(nullValue()))
                .andExpect(jsonPath("$.longitude").value(32.8597));

        var latitudeOnlyMessage = repository.findByMessageId(
                UUID.fromString("730e8400-e29b-41d4-a716-446655440001")
        ).orElseThrow();
        var longitudeOnlyMessage = repository.findByMessageId(
                UUID.fromString("740e8400-e29b-41d4-a716-446655440001")
        ).orElseThrow();

        assertThat(latitudeOnlyMessage.getLatitude()).isEqualTo(39.9334);
        assertThat(latitudeOnlyMessage.getLongitude()).isNull();
        assertThat(latitudeOnlyMessage.getProvinceCode()).isNull();
        assertThat(longitudeOnlyMessage.getLatitude()).isNull();
        assertThat(longitudeOnlyMessage.getLongitude()).isEqualTo(32.8597);
        assertThat(longitudeOnlyMessage.getProvinceCode()).isNull();
    }

    @Test
    void shouldKeepSingleRecordAfterOneHundredDuplicatePosts() throws Exception {
        String requestBody = """
                {
                  "messageId": "750e8400-e29b-41d4-a716-446655440001",
                  "originDeviceId": "RELAY-DEVICE-001",
                  "type": "FIRE",
                  "latitude": null,
                  "longitude": null,
                  "peopleCount": 4,
                  "batteryLevel": 39,
                  "createdAt": "2026-08-20T10:15:00Z"
                }
                """;

        for (int attempt = 0; attempt < 100; attempt++) {
            var result = mockMvc.perform(post("/api/sos")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(requestBody))
                    .andExpect(jsonPath("$.messageId")
                            .value("750e8400-e29b-41d4-a716-446655440001"));

            if (attempt == 0) {
                result.andExpect(status().isCreated());
            } else {
                result.andExpect(status().isOk());
            }
        }

        assertThat(repository.count()).isEqualTo(1);
        assertThat(repository.findByMessageId(
                UUID.fromString("750e8400-e29b-41d4-a716-446655440001")
        )).isPresent();
    }

    @Test
    void shouldGetLocationlessSosByMessageId() throws Exception {
        String messageId = "760e8400-e29b-41d4-a716-446655440001";
        String requestBody = """
                {
                  "messageId": "760e8400-e29b-41d4-a716-446655440001",
                  "originDeviceId": "LOCATIONLESS-GET-001",
                  "type": "SAFE",
                  "latitude": null,
                  "longitude": null,
                  "peopleCount": 2,
                  "batteryLevel": 83,
                  "createdAt": "2026-08-20T10:20:00Z"
                }
                """;

        mockMvc.perform(post("/api/sos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/sos/{messageId}", messageId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.messageId").value(messageId))
                .andExpect(jsonPath("$.latitude").value(nullValue()))
                .andExpect(jsonPath("$.longitude").value(nullValue()));
    }

    @Test
    void shouldRenderPanelsAndExcludeLocationlessSosFromMapPoints() throws Exception {
        String requestBody = """
                {
                  "messageId": "770e8400-e29b-41d4-a716-446655440001",
                  "originDeviceId": "LOCATIONLESS-PANEL-001",
                  "type": "TRAPPED",
                  "latitude": null,
                  "longitude": null,
                  "peopleCount": 2,
                  "batteryLevel": 67,
                  "createdAt": "2026-08-20T10:25:00Z"
                }
                """;

        mockMvc.perform(post("/api/sos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/panel/sos"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/panel/map"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/map/sos"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void shouldReportHealthUp() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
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

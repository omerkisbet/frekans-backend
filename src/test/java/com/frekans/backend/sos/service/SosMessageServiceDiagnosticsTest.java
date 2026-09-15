package com.frekans.backend.sos.service;

import com.frekans.backend.sos.dto.CreateSosDiagnostics;
import com.frekans.backend.sos.entity.SosMessage;
import com.frekans.backend.sos.entity.SosType;
import com.frekans.backend.sos.repository.SosMessageRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SosMessageServiceDiagnosticsTest {

    @Mock
    private SosMessageRepository repository;

    @Mock
    private ProvinceResolverService provinceResolverService;

    @InjectMocks
    private SosMessageService service;

    @Test
    void shouldReturnNeutralDiagnosticsWhenThereAreNoMessages() {
        when(repository.findAllByOrderByReceivedAtDesc()).thenReturn(List.of());

        CreateSosDiagnostics diagnostics = service.diagnostic_Sos();

        assertThat(diagnostics.total_messages()).isZero();
        assertThat(diagnostics.average_battery()).isNull();
        assertThat(diagnostics.minimum_battery()).isNull();
        assertThat(diagnostics.maximum_battery()).isNull();
        assertThat(diagnostics.minimum_created()).isNull();
        assertThat(diagnostics.maximum_created()).isNull();
        assertThat(diagnostics.types()).isEmpty();
    }

    @Test
    void shouldCalculateBatteryDateAndDistinctTypeDiagnostics() {
        SosMessage oldest = message(
                "11111111-1111-1111-1111-111111111111",
                "DEVICE-A",
                SosType.TRAPPED,
                20,
                "2026-09-09T06:00:00Z"
        );

        SosMessage middle = message(
                "22222222-2222-2222-2222-222222222222",
                "DEVICE-B",
                SosType.MEDICAL,
                80,
                "2026-09-09T07:00:00Z"
        );

        SosMessage newest = message(
                "33333333-3333-3333-3333-333333333333",
                "DEVICE-C",
                SosType.TRAPPED,
                50,
                "2026-09-09T08:00:00Z"
        );

        when(repository.findAllByOrderByReceivedAtDesc())
                .thenReturn(List.of(newest, middle, oldest));

        CreateSosDiagnostics diagnostics = service.diagnostic_Sos();

        assertThat(diagnostics.total_messages()).isEqualTo(3);
        assertThat(diagnostics.average_battery()).isEqualTo(50.0);
        assertThat(diagnostics.minimum_battery()).isEqualTo(20);
        assertThat(diagnostics.maximum_battery()).isEqualTo(80);
        assertThat(diagnostics.minimum_created())
                .isEqualTo(Instant.parse("2026-09-09T06:00:00Z"));
        assertThat(diagnostics.maximum_created())
                .isEqualTo(Instant.parse("2026-09-09T08:00:00Z"));
        assertThat(diagnostics.types())
                .containsExactlyInAnyOrder(SosType.TRAPPED, SosType.MEDICAL);
    }

    private SosMessage message(
            String messageId,
            String deviceId,
            SosType type,
            int batteryLevel,
            String createdAt
    ) {
        return new SosMessage(
                UUID.fromString(messageId),
                deviceId,
                type,
                null,
                null,
                1,
                batteryLevel,
                null,
                Instant.parse(createdAt)
        );
    }
}

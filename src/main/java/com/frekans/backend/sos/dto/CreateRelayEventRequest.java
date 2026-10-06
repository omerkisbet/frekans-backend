package com.frekans.backend.sos.dto;

import com.frekans.backend.sos.entity.EventType;
import jakarta.validation.constraints.*;

import java.time.Instant;
import java.util.UUID;

public record CreateRelayEventRequest(

        @NotNull(message = "eventId zorunludur")
        UUID eventId,

        UUID messageId,

        @NotBlank(message = "deviceId zorunludur")
        @Size(
                max = 100,
                message = "deviceId en fazla 100 karakter olabilir"
        )
        String deviceId,

        @NotNull(message = "eventType zorunludur")
        EventType eventType,

        @Min(
                value = 0,
                message = "hopCount negatif olamaz"
        )
        Integer hopCount,

        @Min(
                value = 1,
                message = "copyCount en az 1 olmalidir"
        )
        Integer copyCount,

        @Min(
                value = 0,
                message = "payloadSizeBytes negatif olamaz"
        )
        Integer payloadSizeBytes,

        @Min(
                value = 0,
                message = "batteryLevel 0'dan kucuk olamaz"
        )
        @Max(
                value = 100,
                message = "batteryLevel 100'den buyuk olamaz"
        )
        Integer batteryLevel,

        @PositiveOrZero(
                message = "latencyMs negatif olamaz"
        )
        Long latencyMs,

        @NotNull(message = "createdAt zorunludur")
        Instant createdAt

) {
}
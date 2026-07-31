package com.frekans.backend.sos.dto;

import com.frekans.backend.sos.entity.SosType;
import jakarta.validation.constraints.*;

import java.time.Instant;
import java.util.UUID;

public record CreateSosRequest(

        @NotNull(message = "messageId zorunludur")
        UUID messageId,

        @NotBlank(message = "originDeviceId zorunludur")
        @Size(max = 100, message = "originDeviceId en fazla 100 karakter olabilir")
        String originDeviceId,

        @NotNull(message = "type zorunludur")
        SosType type,

        @NotNull(message = "latitude zorunludur")
        @DecimalMin(value = "-90.0", message = "latitude -90 değerinden küçük olamaz")
        @DecimalMax(value = "90.0", message = "latitude 90 değerinden büyük olamaz")
        Double latitude,

        @NotNull(message = "longitude zorunludur")
        @DecimalMin(value = "-180.0", message = "longitude -180 değerinden küçük olamaz")
        @DecimalMax(value = "180.0", message = "longitude 180 değerinden büyük olamaz")
        Double longitude,

        @NotNull(message = "peopleCount zorunludur")
        @Min(value = 1, message = "peopleCount en az 1 olmalıdır")
        @Max(value = 1000, message = "peopleCount en fazla 1000 olabilir")
        Integer peopleCount,

        @NotNull(message = "batteryLevel zorunludur")
        @Min(value = 0, message = "batteryLevel 0 değerinden küçük olamaz")
        @Max(value = 100, message = "batteryLevel 100 değerinden büyük olamaz")
        Integer batteryLevel,

        @NotNull(message = "createdAt zorunludur")
        Instant createdAt
) {
}
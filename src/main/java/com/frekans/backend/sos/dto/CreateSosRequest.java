package com.frekans.backend.sos.dto;

import com.frekans.backend.sos.entity.SafetyStatus;
import com.frekans.backend.sos.entity.SosTriggerType;
import com.frekans.backend.sos.entity.SosType;
import jakarta.validation.constraints.*;

import java.time.Instant;
import java.util.UUID;

public record CreateSosRequest(

        @NotNull(message = "messageId zorunludur")
        UUID messageId,

        @NotBlank(message = "originDeviceId zorunludur")
        @Size(
                max = 100,
                message = "originDeviceId en fazla 100 karakter olabilir"
        )
        String originDeviceId,

        @NotNull(message = "type zorunludur")
        SosType type,

        @DecimalMin(
                value = "-90.0",
                message = "latitude -90 degerinden kucuk olamaz"
        )
        @DecimalMax(
                value = "90.0",
                message = "latitude 90 degerinden buyuk olamaz"
        )
        Double latitude,

        @DecimalMin(
                value = "-180.0",
                message = "longitude -180 degerinden kucuk olamaz"
        )
        @DecimalMax(
                value = "180.0",
                message = "longitude 180 degerinden buyuk olamaz"
        )
        Double longitude,

        @NotNull(message = "peopleCount zorunludur")
        @Min(
                value = 1,
                message = "peopleCount en az 1 olmalidir"
        )
        @Max(
                value = 1000,
                message = "peopleCount en fazla 1000 olabilir"
        )
        Integer peopleCount,

        @NotNull(message = "batteryLevel zorunludur")
        @Min(
                value = 0,
                message = "batteryLevel 0 degerinden kucuk olamaz"
        )
        @Max(
                value = 100,
                message = "batteryLevel 100 degerinden buyuk olamaz"
        )
        Integer batteryLevel,

        @Size(
                max = 160,
                message = "note en fazla 160 karakter olabilir"
        )
        String note,

        @NotNull(message = "createdAt zorunludur")
        Instant createdAt,

        @NotNull(message = "keyVersion zorunludur")
        @Min(
                value = 1,
                message = "keyVersion en az 1 olmalidir"
        )
        Integer keyVersion,

        @NotNull(message = "signatureVersion zorunludur")
        @Min(
                value = 1,
                message = "signatureVersion en az 1 olmalidir"
        )
        @Max(
                value = 1,
                message = "Su anda sadece signatureVersion 1 desteklenmektedir"
        )
        Short signatureVersion,

        @NotBlank(message = "signature zorunludur")
        @Size(
                max = 512,
                message = "signature cok uzun"
        )
        String signature,

        @NotNull(message = "expiresAt zorunludur")
        Instant expiresAt,

        @NotBlank(message = "priority zorunludur")
        @Size(
                max = 30,
                message = "priority en fazla 30 karakter olabilir"
        )
        String priority,

        @NotNull(message = "maxHopCount zorunludur")
        @Min(
                value = 1,
                message = "maxHopCount en az 1 olmalidir"
        )
        @Max(
                value = 255,
                message = "maxHopCount en fazla 255 olabilir"
        )
        Integer maxHopCount,

        // Smart SOS metadata
        UUID incidentId,

        SosTriggerType triggerType,

        SafetyStatus safetyStatus

) {

        
        public CreateSosRequest(
                UUID messageId,
                String originDeviceId,
                SosType type,
                Double latitude,
                Double longitude,
                Integer peopleCount,
                Integer batteryLevel,
                String note,
                Instant createdAt,
                Integer keyVersion,
                Short signatureVersion,
                String signature,
                Instant expiresAt,
                String priority,
                Integer maxHopCount
        ) {
                this(
                        messageId,
                        originDeviceId,
                        type,
                        latitude,
                        longitude,
                        peopleCount,
                        batteryLevel,
                        note,
                        createdAt,
                        keyVersion,
                        signatureVersion,
                        signature,
                        expiresAt,
                        priority,
                        maxHopCount,
                        null,
                        null,
                        null
                );
        }
}
package com.frekans.backend.sos.dto;



import com.frekans.backend.sos.entity.SafetyStatus;
import com.frekans.backend.sos.entity.SosMessage;
import com.frekans.backend.sos.entity.SosTriggerType;
import com.frekans.backend.sos.entity.SosType;

import java.time.Instant;
import java.util.UUID;

public record SosResponse(
        Long id,
        UUID messageId,
        String originDeviceId,
        SosType type,
        Double latitude,
        Double longitude,
        Integer peopleCount,
        Integer batteryLevel,
        String note,
        Instant createdAt,
        Instant receivedAt,
        UUID incidentId,
        SosTriggerType triggerType,
        SafetyStatus safetyStatus
) {

    public static SosResponse from(SosMessage message) {
        return new SosResponse(
                message.getId(),
                message.getMessageId(),
                message.getOriginDeviceId(),
                message.getType(),
                message.getLatitude(),
                message.getLongitude(),
                message.getPeopleCount(),
                message.getBatteryLevel(),
                message.getMessage(),
                message.getCreatedAt(),
                message.getReceivedAt(),
                message.getIncidentId(),
                message.getTriggerType(),
                message.getSafetyStatus()

        );
    }
}
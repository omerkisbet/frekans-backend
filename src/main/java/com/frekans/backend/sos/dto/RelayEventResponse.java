package com.frekans.backend.sos.dto;

import com.frekans.backend.sos.entity.EventType;
import com.frekans.backend.sos.entity.EventType;
import com.frekans.backend.sos.entity.RelayEvent;


import java.time.Instant;
import java.util.UUID;

public record RelayEventResponse(

        Long id,
        UUID eventId,
        UUID messageId,
        String deviceId,
        EventType eventType,
        Integer hopCount,
        Integer copyCount,
        Integer payloadSizeBytes,
        Integer batteryLevel,
        Long latencyMs,
        Instant createdAt,
        Instant receivedAt
) {

    public static RelayEventResponse from(
            RelayEvent event
    ) {
        return new RelayEventResponse(
                event.getId(),
                event.getEventId(),
                event.getMessageId(),
                event.getDeviceId(),
                event.getEventType(),
                event.getHopCount(),
                event.getCopyCount(),
                event.getPayloadSizeBytes(),
                event.getBatteryLevel(),
                event.getLatencyMs(),
                event.getCreatedAt(),
                event.getReceivedAt()
        );
    }
}
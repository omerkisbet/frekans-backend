package com.frekans.backend.sos.dto;

import com.frekans.backend.sos.entity.SosType;

import java.time.Instant;
import java.util.UUID;

public record SosMapPointResponse(
        UUID messageId,
        Double latitude,
        Double longitude,
        SosType type,
        Integer peopleCount,
        Instant receivedAt


) {

}

package com.frekans.backend.sos.dto;

import com.frekans.backend.sos.entity.SosType;

import java.time.Instant;
import java.util.List;

public record CreateSosDiagnostics(
        Integer total_messages,
        Integer average_battery,
        Integer minimum_battery,
        Integer maximum_battery,
        Instant minimum_created,
        Instant maximum_created,
        List<SosType> types
) {
}

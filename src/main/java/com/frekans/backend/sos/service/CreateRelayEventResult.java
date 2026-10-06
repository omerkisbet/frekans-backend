package com.frekans.backend.sos.service;

import com.frekans.backend.sos.dto.RelayEventResponse;

public record CreateRelayEventResult(
        RelayEventResponse response,
        boolean created
) {
}
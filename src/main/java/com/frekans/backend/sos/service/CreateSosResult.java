package com.frekans.backend.sos.service;

import com.frekans.backend.sos.dto.SosResponse;

public record CreateSosResult(
        SosResponse response,
        boolean created
) {
}//response api for sos result
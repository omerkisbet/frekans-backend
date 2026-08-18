package com.frekans.backend.sos.dto;

import jakarta.validation.constraints.NotNull;

public record ProvinceMapResponse(
        Short provinceCode,
        Long sosCount,
        String level
){}


package com.frekans.backend.sos.dto;

public record SosSummaryResponse(
        long activeSos,
        long resolvedSos,
        long activeUnknownLocation
) {
}//operasyonel ozet: acik olaylar, kapanmis olaylar ve haritada gosterilemeyen acik olaylar

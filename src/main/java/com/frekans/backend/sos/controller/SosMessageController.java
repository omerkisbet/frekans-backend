package com.frekans.backend.sos.controller;

import com.frekans.backend.sos.dto.CreateSosRequest;
import com.frekans.backend.sos.dto.SosResponse;
import com.frekans.backend.sos.dto.SosSummaryResponse;
import com.frekans.backend.sos.entity.SosStatus;
import com.frekans.backend.sos.service.CreateSosResult;
import com.frekans.backend.sos.service.SosMessageService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/sos")
public class SosMessageController {

    private final SosMessageService service;

    public SosMessageController(SosMessageService service) {
        this.service =service;
    }

    @PostMapping
    public ResponseEntity<SosResponse> create(
            @Valid @RequestBody CreateSosRequest request
    ) {
        CreateSosResult result =service.create(request);
        HttpStatus status =result.created()
                ?HttpStatus.CREATED
                :HttpStatus.OK;

        return ResponseEntity.status(status).body(result.response());
    }
    /**
     * Opsiyonel filtreler: status, provinceCode, since.
     * since ISO-8601 instant'tir ve SOS'un backend'e ulasma zamanina (receivedAt) gore calisir.
     * Gecersiz status veya bozuk since degeri 400 uretir.
     */
    @GetMapping
    public List<SosResponse> getAll(
            @RequestParam(required = false) SosStatus status,
            @RequestParam(required = false) Short provinceCode,
            @RequestParam(required = false) Instant since
    ) {
        return service.search(status, provinceCode, since);
    }
    @GetMapping("/summary")
    public SosSummaryResponse getSummary() {
        return service.getSummary();
    }
    @GetMapping("/{messageId}")
    public SosResponse getByMessageId(
            @PathVariable UUID messageId
    ) {
        return service.getByMessageId(messageId);
    }
    @PatchMapping("/{messageId}/resolve")
    public SosResponse resolve(
            @PathVariable UUID messageId
    ) {
        return service.resolve(messageId);
    }
}//sos api
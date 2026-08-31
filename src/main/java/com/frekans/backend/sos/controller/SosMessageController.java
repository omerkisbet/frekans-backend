package com.frekans.backend.sos.controller;

import com.frekans.backend.sos.dto.CreateSosDiagnostics;
import com.frekans.backend.sos.dto.CreateSosRequest;
import com.frekans.backend.sos.dto.SosResponse;
import com.frekans.backend.sos.entity.SosMessage;
import com.frekans.backend.sos.service.CreateSosResult;
import com.frekans.backend.sos.service.SosMessageService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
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
    @GetMapping
    public List<SosResponse> getAll() {
        return service.getAll();
    }
    @GetMapping("/{messageId}")
    public SosResponse getByMessageId(
            @PathVariable UUID messageId
    ) {
        return service.getByMessageId(messageId);
    }

    @GetMapping("/diagnostics")
    public CreateSosDiagnostics diagnostics(List<SosMessage> messages){
        return service.diagnostic_Sos(messages);



    }

}//sos api
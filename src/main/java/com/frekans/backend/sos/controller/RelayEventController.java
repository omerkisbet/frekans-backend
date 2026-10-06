package com.frekans.backend.sos.controller;

import com.frekans.backend.sos.dto.CreateRelayEventRequest;
import com.frekans.backend.sos.dto.RelayEventResponse;
import com.frekans.backend.sos.service.CreateRelayEventResult;
import com.frekans.backend.sos.service.RelayEventService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/relay-events")
public class RelayEventController {

    private final RelayEventService service;

    public RelayEventController(
            RelayEventService service
    ) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<RelayEventResponse> create(
            @Valid
            @RequestBody
            CreateRelayEventRequest request
    ) {

        CreateRelayEventResult result =
                service.create(request);

        HttpStatus status =
                result.created()
                        ? HttpStatus.CREATED
                        : HttpStatus.OK;

        return ResponseEntity
                .status(status)
                .body(result.response());
    }

    @GetMapping(
            "/message/{messageId}"
    )
    public List<RelayEventResponse>
    getByMessageId(
            @PathVariable
            UUID messageId
    ) {

        return service.getByMessageId(
                messageId
        );
    }

    @GetMapping(
            "/{eventId}"
    )
    public RelayEventResponse getByEventId(
            @PathVariable
            UUID eventId
    ) {

        return service.getByEventId(
                eventId
        );
    }
}
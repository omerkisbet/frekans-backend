package com.frekans.backend.sos.service;

import com.frekans.backend.sos.dto.CreateRelayEventRequest;
import com.frekans.backend.sos.dto.RelayEventResponse;
import com.frekans.backend.sos.entity.RelayEvent;
import com.frekans.backend.sos.repository.RelayEventRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class RelayEventService {

    private final RelayEventRepository repository;

    public RelayEventService(
            RelayEventRepository repository
    ) {
        this.repository = repository;
    }

    @Transactional
    public CreateRelayEventResult create(
            CreateRelayEventRequest request
    ) {

        String normalizedDeviceId =
                request.deviceId().trim();

        /*
         * Normal durumda duplicate event'i burada yakalariz.
         */
        var existing =
                repository.findByeventId(
                        request.eventId()
                );

        if (existing.isPresent()) {

            return new CreateRelayEventResult(
                    RelayEventResponse.from(
                            existing.get()
                    ),
                    false
            );
        }

        RelayEvent event =
                new RelayEvent(
                        request.eventId(),
                        request.messageId(),
                        normalizedDeviceId,
                        request.eventType(),
                        request.hopCount(),
                        request.copyCount(),
                        request.payloadSizeBytes(),
                        request.batteryLevel(),
                        request.latencyMs(),
                        request.createdAt()
                );

        try {

            RelayEvent saved =
                    repository.saveAndFlush(event);

            return new CreateRelayEventResult(
                    RelayEventResponse.from(saved),
                    true
            );

        } catch (
                DataIntegrityViolationException exception
        ) {

            /*
             * Iki ayni event ayni anda gelirse:
             *
             * findByEventId() ikisinde de bos donebilir.
             * DB'deki UNIQUE(event_id) son savunma hattidir.
             */

            RelayEvent duplicate =
                    repository
                            .findByeventId(
                                    request.eventId()
                            )
                            .orElseThrow(
                                    () -> exception
                            );

            return new CreateRelayEventResult(
                    RelayEventResponse.from(
                            duplicate
                    ),
                    false
            );
        }
    }

    @Transactional(readOnly = true)
    public List<RelayEventResponse>
    getByMessageId(UUID messageId) {

        return repository
                .findAllByMessageIdOrderByCreatedAtAsc(
                        messageId
                )
                .stream()
                .map(RelayEventResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public RelayEventResponse getByEventId(
            UUID eventId
    ) {

        RelayEvent event =
                repository
                        .findByeventId(eventId)
                        .orElseThrow(
                                () ->
                                        new IllegalArgumentException(
                                                "Relay event bulunamadi: "
                                                        + eventId
                                        )
                        );

        return RelayEventResponse.from(event);
    }
}
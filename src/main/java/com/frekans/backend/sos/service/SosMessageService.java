package com.frekans.backend.sos.service;

import com.frekans.backend.common.exception.SosMessageNotFoundException;
import com.frekans.backend.sos.dto.CreateSosRequest;
import com.frekans.backend.sos.dto.SosResponse;
import com.frekans.backend.sos.entity.SosMessage;
import com.frekans.backend.sos.repository.SosMessageRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class SosMessageService {

    private final SosMessageRepository repository;

    public SosMessageService(SosMessageRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public CreateSosResult create(CreateSosRequest request) {
        var existingMessage = repository.findByMessageId(request.messageId());

        if (existingMessage.isPresent()) {
            return new CreateSosResult(
                    SosResponse.from(existingMessage.get()),
                    false
            );
        }

        SosMessage message = new SosMessage(
                request.messageId(),
                request.originDeviceId().trim(),
                request.type(),
                request.latitude(),
                request.longitude(),
                request.peopleCount(),
                request.batteryLevel(),
                request.createdAt()
        );

        try {
            SosMessage savedMessage = repository.saveAndFlush(message);

            return new CreateSosResult(
                    SosResponse.from(savedMessage),
                    true
            );
        } catch (DataIntegrityViolationException exception) {
           
            SosMessage existing = repository.findByMessageId(request.messageId())
                    .orElseThrow(() -> exception);

            return new CreateSosResult(
                    SosResponse.from(existing),
                    false
            );
        }
    }

    @Transactional(readOnly = true)
    public List<SosResponse> getAll() {
        return repository.findAllByOrderByReceivedAtDesc()
                .stream()
                .map(SosResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public SosResponse getByMessageId(UUID messageId) {
        return repository.findByMessageId(messageId)
                .map(SosResponse::from)
                .orElseThrow(() -> new SosMessageNotFoundException(messageId));
    }
}
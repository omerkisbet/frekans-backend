package com.frekans.backend.sos.repository;

import com.frekans.backend.sos.entity.RelayEvent;
import com.frekans.backend.sos.entity.SosMessage;
import com.frekans.backend.sos.entity.EventType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RelayEventRepository extends JpaRepository<RelayEvent,Long> {

    Optional<RelayEvent> findByeventId(UUID eventId);
    boolean existsByEventId(UUID eventId);
    List<RelayEvent> findAllByMessageIdOrderByCreatedAtAsc(UUID messageId);
}

package com.frekans.backend.sos.repository;


import com.frekans.backend.sos.entity.SosMessage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SosMessageRepository extends JpaRepository<SosMessage, Long> {

    Optional<SosMessage> findByMessageId(UUID messageId);

    List<SosMessage> findAllByOrderByReceivedAtDesc();
}
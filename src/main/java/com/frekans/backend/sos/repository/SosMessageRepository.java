package com.frekans.backend.sos.repository;


import com.frekans.backend.sos.entity.SosMessage;
import com.frekans.backend.sos.repository.projection.ProvinceSosCount;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SosMessageRepository extends JpaRepository<SosMessage, Long> {

    Optional<SosMessage> findByMessageId(UUID messageId);

    List<SosMessage> findAllByOrderByReceivedAtDesc();

    @Query("""
    select m.provinceCode as provinceCode,
           count(m) as sosCount
    from SosMessage m
    where m.provinceCode is not null
    group by m.provinceCode
    order by m.provinceCode
""")
    List<ProvinceSosCount> countSosByProvince();
}
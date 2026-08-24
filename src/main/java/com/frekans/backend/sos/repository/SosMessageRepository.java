package com.frekans.backend.sos.repository;


import com.frekans.backend.sos.entity.SosMessage;
import com.frekans.backend.sos.entity.SosStatus;
import com.frekans.backend.sos.repository.projection.ProvinceSosCount;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SosMessageRepository extends JpaRepository<SosMessage, Long>, JpaSpecificationExecutor<SosMessage> {

    Optional<SosMessage> findByMessageId(UUID messageId);

    List<SosMessage> findAllByOrderByReceivedAtDesc();

    List<SosMessage> findByStatusOrderByReceivedAtDesc(SosStatus status);

    long countByStatus(SosStatus status);

    /**
     * Resolve akisi icin satir kilidiyle okuma. Es zamanli iki resolve cagrisinda
     * ikinci transaction ilk transaction commit edene kadar bekler ve guncel
     * (RESOLVED) satiri gorur; boylece ilk resolvedAt korunur.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select m from SosMessage m where m.messageId = :messageId")
    Optional<SosMessage> findByMessageIdForUpdate(@Param("messageId") UUID messageId);

    /**
     * Konumu bilinmedigi icin haritada normal bir marker olarak gosterilemeyen
     * fakat gecerli olan olaylarin sayisi.
     */
    @Query("""
    select count(m)
    from SosMessage m
    where m.status = :status
      and (m.latitude is null or m.longitude is null)
""")
    long countByStatusAndUnknownLocation(@Param("status") SosStatus status);

    @Query("""
    select m.provinceCode as provinceCode,
           count(m) as sosCount
    from SosMessage m
    where m.provinceCode is not null
      and m.status = :status
    group by m.provinceCode
    order by m.provinceCode
""")
    List<ProvinceSosCount> countSosByProvince(@Param("status") SosStatus status);
}

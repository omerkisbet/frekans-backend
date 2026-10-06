package com.frekans.backend.sos.repository;

import com.frekans.backend.sos.entity.SosMessage;
import com.frekans.backend.sos.repository.projection.ProvinceSosCount;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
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

    @Modifying
    @Query(value = """
        INSERT INTO sos_messages (
            message_id,
            origin_device_id,
            sos_type,
            latitude,
            longitude,
            people_count,
            battery_level,
            note,
            created_at,
            province_code,
            key_version,
            signature_version,
            signature,
            expires_at,
            priority,
            max_hop_count,
            signature_verified,
            signature_verified_at
        )
        VALUES (
            :messageId,
            :originDeviceId,
            :sosType,
            :latitude,
            :longitude,
            :peopleCount,
            :batteryLevel,
            :note,
            :createdAt,
            :provinceCode,
            :keyVersion,
            :signatureVersion,
            :signature,
            :expiresAt,
            :priority,
            :maxHopCount,
            :signatureVerified,
            :signatureVerifiedAt
        )
        ON CONFLICT (message_id) DO NOTHING
        """, nativeQuery = true)
    int insertIfAbsent(
            @Param("messageId") UUID messageId,
            @Param("originDeviceId") String originDeviceId,
            @Param("sosType") String sosType,
            @Param("latitude") Double latitude,
            @Param("longitude") Double longitude,
            @Param("peopleCount") Integer peopleCount,
            @Param("batteryLevel") Integer batteryLevel,
            @Param("note") String note,
            @Param("createdAt") Instant createdAt,
            @Param("provinceCode") Short provinceCode,
            @Param("keyVersion") Integer keyVersion,
            @Param("signatureVersion") Short signatureVersion,
            @Param("signature") String signature,
            @Param("expiresAt") Instant expiresAt,
            @Param("priority") String priority,
            @Param("maxHopCount") Integer maxHopCount,
            @Param("signatureVerified") Boolean signatureVerified,
            @Param("signatureVerifiedAt") Instant signatureVerifiedAt
    );
}
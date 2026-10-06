package com.frekans.backend.device.repository;

import com.frekans.backend.device.entity.DeviceKey;
import com.frekans.backend.device.entity.DeviceKeyStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface DeviceKeyRepository
        extends JpaRepository<DeviceKey, Long> {

    Optional<DeviceKey>
    findFirstByDeviceIdAndStatusOrderByKeyVersionDesc(
            String deviceId,
            DeviceKeyStatus status
    );

    Optional<DeviceKey>
    findFirstByDeviceIdOrderByKeyVersionDesc(
            String deviceId
    );

    Optional<DeviceKey>
    findByDeviceIdAndKeyVersion(
            String deviceId,
            Integer keyVersion
    );

    Optional<DeviceKey>
    findByPublicKeyFingerprint(
            String publicKeyFingerprint
    );

    boolean existsByPublicKeyFingerprint(
            String publicKeyFingerprint
    );
}
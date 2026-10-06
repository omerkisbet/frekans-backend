package com.frekans.backend.device.service;

import com.frekans.backend.device.entity.DeviceKey;
import com.frekans.backend.device.entity.DeviceKeyStatus;
import com.frekans.backend.device.repository.DeviceKeyRepository;
import jakarta.transaction.Transactional;
import org.springframework.stereotype.Service;

import java.security.KeyFactory;
import java.security.MessageDigest;
import java.security.PublicKey;
import java.security.interfaces.ECPublicKey;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import java.util.HexFormat;

@Service
public class DeviceKeyRegistrationService {

    private static final String EXPECTED_ALGORITHM = "EC";

    private final DeviceKeyRepository repository;

    public DeviceKeyRegistrationService(
            DeviceKeyRepository repository
    ) {
        this.repository = repository;
    }

    @Transactional
    public DeviceKey register(
            String deviceId,
            String publicKeyBase64
    ) {
        String normalizedDeviceId =
                normalizeDeviceId(deviceId);

        byte[] encodedKey =
                decodeBase64(publicKeyBase64);

        PublicKey publicKey =
                parseAndValidateEcKey(encodedKey);

        String fingerprint =
                sha256Hex(publicKey.getEncoded());

        var existingByFingerprint =
                repository.findByPublicKeyFingerprint(
                        fingerprint
                );

        if (existingByFingerprint.isPresent()) {
            DeviceKey existing =
                    existingByFingerprint.get();

            if (!existing.getDeviceId()
                    .equals(normalizedDeviceId)) {
                throw new IllegalArgumentException(
                        "Public key is already registered to another device"
                );
            }

            return existing;
        }

        int nextVersion = repository
                .findFirstByDeviceIdOrderByKeyVersionDesc(
                        normalizedDeviceId
                )
                .map(key -> key.getKeyVersion() + 1)
                .orElse(1);

        repository
                .findFirstByDeviceIdAndStatusOrderByKeyVersionDesc(
                        normalizedDeviceId,
                        DeviceKeyStatus.ACTIVE
                )
                .ifPresent(DeviceKey::revoke);

        DeviceKey deviceKey = new DeviceKey(
                normalizedDeviceId,
                Base64.getEncoder()
                        .encodeToString(
                                publicKey.getEncoded()
                        ),
                fingerprint,
                EXPECTED_ALGORITHM,
                nextVersion
        );

        return repository.save(deviceKey);
    }

    private String normalizeDeviceId(
            String deviceId
    ) {
        if (deviceId == null) {
            throw new IllegalArgumentException(
                    "deviceId is required"
            );
        }

        String normalized = deviceId.trim();

        if (normalized.isEmpty()) {
            throw new IllegalArgumentException(
                    "deviceId cannot be blank"
            );
        }

        if (normalized.length() > 100) {
            throw new IllegalArgumentException(
                    "deviceId cannot exceed 100 characters"
            );
        }

        return normalized;
    }

    private byte[] decodeBase64(
            String publicKeyBase64
    ) {
        if (publicKeyBase64 == null ||
                publicKeyBase64.isBlank()) {
            throw new IllegalArgumentException(
                    "publicKeyBase64 is required"
            );
        }

        try {
            return Base64
                    .getDecoder()
                    .decode(publicKeyBase64);
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException(
                    "Public key is not valid Base64",
                    exception
            );
        }
    }

    private PublicKey parseAndValidateEcKey(
            byte[] encodedKey
    ) {
        try {
            KeyFactory keyFactory =
                    KeyFactory.getInstance("EC");

            PublicKey publicKey =
                    keyFactory.generatePublic(
                            new X509EncodedKeySpec(
                                    encodedKey
                            )
                    );

            if (!(publicKey instanceof ECPublicKey ecKey)) {
                throw new IllegalArgumentException(
                        "Public key must be EC"
                );
            }

            int fieldSize = ecKey
                    .getParams()
                    .getCurve()
                    .getField()
                    .getFieldSize();

            if (fieldSize != 256) {
                throw new IllegalArgumentException(
                        "Relqor V1 requires a 256-bit EC key"
                );
            }

            return publicKey;

        } catch (IllegalArgumentException exception) {
            throw exception;

        } catch (Exception exception) {
            throw new IllegalArgumentException(
                    "Invalid EC public key",
                    exception
            );
        }
    }

    private String sha256Hex(
            byte[] value
    ) {
        try {
            byte[] digest = MessageDigest
                    .getInstance("SHA-256")
                    .digest(value);

            return HexFormat
                    .of()
                    .formatHex(digest);

        } catch (Exception exception) {
            throw new IllegalStateException(
                    "SHA-256 unavailable",
                    exception
            );
        }
    }
}
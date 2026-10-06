package com.frekans.backend.security.signature;

import com.frekans.backend.device.entity.DeviceKey;
import com.frekans.backend.device.repository.DeviceKeyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.security.spec.ECGenParameterSpec;
import java.time.Instant;
import java.util.Base64;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SosSignatureVerificationServiceTest {

    private DeviceKeyRepository repository;
    private SosSignatureVerificationService service;

    @BeforeEach
    void setUp() {
        repository = mock(DeviceKeyRepository.class);

        service =
                new SosSignatureVerificationService(
                        repository
                );
    }

    @Test
    void validSignatureIsAccepted() throws Exception {

        KeyPair keyPair = newKeyPair();

        var payload = samplePayload();

        String signature =
                sign(payload, keyPair);

        when(repository.findByDeviceIdAndKeyVersion(
                "ANDROID-DEVICE-1",
                1
        )).thenReturn(
                Optional.of(
                        deviceKey(
                                "ANDROID-DEVICE-1",
                                keyPair,
                                1
                        )
                )
        );

        assertDoesNotThrow(() ->
                service.verifyOrThrow(
                        "ANDROID-DEVICE-1",
                        1,
                        payload,
                        signature
                )
        );
    }

    @Test
    void modifiedPayloadIsRejected() throws Exception {

        KeyPair keyPair = newKeyPair();

        var original = samplePayload();

        String signature =
                sign(original, keyPair);

        var modified =
                new SosSignaturePayloadV1.Payload(
                        original.messageId(),
                        original.originDeviceId(),
                        original.type(),
                        original.latitude(),
                        original.longitude(),
                        99,
                        original.batteryLevel(),
                        original.note(),
                        original.createdAt(),
                        original.expiresAt(),
                        original.priority(),
                        original.maxHopCount()
                );

        when(repository.findByDeviceIdAndKeyVersion(
                "ANDROID-DEVICE-1",
                1
        )).thenReturn(
                Optional.of(
                        deviceKey(
                                "ANDROID-DEVICE-1",
                                keyPair,
                                1
                        )
                )
        );

        assertThrows(
                SecurityException.class,
                () -> service.verifyOrThrow(
                        "ANDROID-DEVICE-1",
                        1,
                        modified,
                        signature
                )
        );
    }

    @Test
    void unknownKeyIsRejected() {

        when(repository.findByDeviceIdAndKeyVersion(
                "ANDROID-DEVICE-1",
                1
        )).thenReturn(Optional.empty());

        assertThrows(
                SecurityException.class,
                () -> service.verifyOrThrow(
                        "ANDROID-DEVICE-1",
                        1,
                        samplePayload(),
                        "AAAA"
                )
        );
    }

    @Test
    void revokedKeyIsRejected() throws Exception {

        KeyPair keyPair = newKeyPair();

        DeviceKey key =
                deviceKey(
                        "ANDROID-DEVICE-1",
                        keyPair,
                        1
                );

        key.revoke();

        when(repository.findByDeviceIdAndKeyVersion(
                "ANDROID-DEVICE-1",
                1
        )).thenReturn(
                Optional.of(key)
        );

        assertThrows(
                SecurityException.class,
                () -> service.verifyOrThrow(
                        "ANDROID-DEVICE-1",
                        1,
                        samplePayload(),
                        "AAAA"
                )
        );
    }

    @Test
    void deviceIdentityMismatchIsRejected()
            throws Exception {

        KeyPair keyPair = newKeyPair();

        when(repository.findByDeviceIdAndKeyVersion(
                anyString(),
                anyInt()
        )).thenReturn(
                Optional.of(
                        deviceKey(
                                "ANDROID-DEVICE-2",
                                keyPair,
                                1
                        )
                )
        );

        assertThrows(
                SecurityException.class,
                () -> service.verifyOrThrow(
                        "ANDROID-DEVICE-2",
                        1,
                        samplePayload(),
                        "AAAA"
                )
        );

        verifyNoInteractions(repository);
    }

    @Test
    void invalidBase64SignatureIsRejected()
            throws Exception {

        KeyPair keyPair = newKeyPair();

        when(repository.findByDeviceIdAndKeyVersion(
                "ANDROID-DEVICE-1",
                1
        )).thenReturn(
                Optional.of(
                        deviceKey(
                                "ANDROID-DEVICE-1",
                                keyPair,
                                1
                        )
                )
        );

        assertThrows(
                SecurityException.class,
                () -> service.verifyOrThrow(
                        "ANDROID-DEVICE-1",
                        1,
                        samplePayload(),
                        "%%%INVALID%%%"
                )
        );
    }

    @Test
    void signatureFromDifferentKeyIsRejected()
            throws Exception {

        KeyPair registeredKey = newKeyPair();
        KeyPair attackerKey = newKeyPair();

        var payload = samplePayload();

        String attackerSignature =
                sign(payload, attackerKey);

        when(repository.findByDeviceIdAndKeyVersion(
                "ANDROID-DEVICE-1",
                1
        )).thenReturn(
                Optional.of(
                        deviceKey(
                                "ANDROID-DEVICE-1",
                                registeredKey,
                                1
                        )
                )
        );

        assertThrows(
                SecurityException.class,
                () -> service.verifyOrThrow(
                        "ANDROID-DEVICE-1",
                        1,
                        payload,
                        attackerSignature
                )
        );
    }

    private SosSignaturePayloadV1.Payload
    samplePayload() {

        return new SosSignaturePayloadV1.Payload(
                UUID.fromString(
                        "12345678-1234-4234-8234-123456789abc"
                ),
                "ANDROID-DEVICE-1",
                "OTHER",
                36.8,
                34.6,
                1,
                50,
                "TEST ONLY",
                Instant.parse(
                        "2026-09-16T08:00:00.123Z"
                ),
                Instant.parse(
                        "2026-09-18T08:00:00.123Z"
                ),
                "CRITICAL",
                15
        );
    }

    private DeviceKey deviceKey(
            String deviceId,
            KeyPair pair,
            int version
    ) {

        return new DeviceKey(
                deviceId,
                Base64.getEncoder()
                        .encodeToString(
                                pair.getPublic()
                                        .getEncoded()
                        ),
                "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa",
                "EC",
                version
        );
    }

    private KeyPair newKeyPair()
            throws Exception {

        KeyPairGenerator generator =
                KeyPairGenerator.getInstance("EC");

        generator.initialize(
                new ECGenParameterSpec(
                        "secp256r1"
                )
        );

        return generator.generateKeyPair();
    }

    private String sign(
            SosSignaturePayloadV1.Payload payload,
            KeyPair keyPair
    ) throws Exception {

        byte[] bytes =
                SosSignaturePayloadV1.encode(
                        payload
                );

        Signature signer =
                Signature.getInstance(
                        "SHA256withECDSA"
                );

        signer.initSign(
                keyPair.getPrivate()
        );

        signer.update(bytes);

        return Base64
                .getEncoder()
                .encodeToString(
                        signer.sign()
                );
    }
}
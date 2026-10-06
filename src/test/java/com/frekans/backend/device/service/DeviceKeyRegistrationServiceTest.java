package com.frekans.backend.device.service;

import com.frekans.backend.device.entity.DeviceKey;
import com.frekans.backend.device.entity.DeviceKeyStatus;
import com.frekans.backend.device.repository.DeviceKeyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.security.KeyPairGenerator;
import java.security.spec.ECGenParameterSpec;
import java.util.Base64;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class DeviceKeyRegistrationServiceTest {

    private DeviceKeyRepository repository;
    private DeviceKeyRegistrationService service;

    @BeforeEach
    void setUp() {
        repository = mock(DeviceKeyRepository.class);
        service = new DeviceKeyRegistrationService(repository);

        when(repository.save(any(DeviceKey.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void firstRegistrationCreatesVersionOneActiveKey() throws Exception {

        String publicKey = newEcPublicKeyBase64();

        when(repository.findByPublicKeyFingerprint(anyString()))
                .thenReturn(Optional.empty());

        when(repository.findFirstByDeviceIdOrderByKeyVersionDesc(
                "ANDROID-DEVICE-1"
        )).thenReturn(Optional.empty());

        when(repository.findFirstByDeviceIdAndStatusOrderByKeyVersionDesc(
                "ANDROID-DEVICE-1",
                DeviceKeyStatus.ACTIVE
        )).thenReturn(Optional.empty());

        DeviceKey result = service.register(
                "ANDROID-DEVICE-1",
                publicKey
        );

        assertEquals("ANDROID-DEVICE-1", result.getDeviceId());
        assertEquals(1, result.getKeyVersion());
        assertEquals(DeviceKeyStatus.ACTIVE, result.getStatus());
        assertNull(result.getRevokedAt());

        assertEquals("EC", result.getKeyAlgorithm());

        assertNotNull(result.getPublicKeyFingerprint());
        assertEquals(64, result.getPublicKeyFingerprint().length());

        verify(repository, times(1))
                .save(any(DeviceKey.class));
    }

    @Test
    void sameKeyForSameDeviceIsIdempotent() throws Exception {

        String publicKey = newEcPublicKeyBase64();

        DeviceKey existing = new DeviceKey(
                "ANDROID-DEVICE-1",
                publicKey,
                "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa",
                "EC",
                1
        );

        when(repository.findByPublicKeyFingerprint(anyString()))
                .thenReturn(Optional.of(existing));

        DeviceKey result = service.register(
                "ANDROID-DEVICE-1",
                publicKey
        );

        assertSame(existing, result);

        verify(repository, never())
                .save(any(DeviceKey.class));
    }

    @Test
    void newKeyRotatesPreviousActiveKey() throws Exception {

        String oldPublicKey = newEcPublicKeyBase64();
        String newPublicKey = newEcPublicKeyBase64();

        DeviceKey oldKey = new DeviceKey(
                "ANDROID-DEVICE-1",
                oldPublicKey,
                "bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb",
                "EC",
                1
        );

        when(repository.findByPublicKeyFingerprint(anyString()))
                .thenReturn(Optional.empty());

        when(repository.findFirstByDeviceIdOrderByKeyVersionDesc(
                "ANDROID-DEVICE-1"
        )).thenReturn(Optional.of(oldKey));

        when(repository.findFirstByDeviceIdAndStatusOrderByKeyVersionDesc(
                "ANDROID-DEVICE-1",
                DeviceKeyStatus.ACTIVE
        )).thenReturn(Optional.of(oldKey));

        DeviceKey result = service.register(
                "ANDROID-DEVICE-1",
                newPublicKey
        );

        assertEquals(2, result.getKeyVersion());
        assertEquals(DeviceKeyStatus.ACTIVE, result.getStatus());

        assertEquals(
                DeviceKeyStatus.REVOKED,
                oldKey.getStatus()
        );

        assertNotNull(oldKey.getRevokedAt());

        verify(repository, times(1))
                .save(any(DeviceKey.class));
    }

    @Test
    void samePublicKeyCannotBelongToAnotherDevice() throws Exception {

        String publicKey = newEcPublicKeyBase64();

        DeviceKey existing = new DeviceKey(
                "ANDROID-DEVICE-1",
                publicKey,
                "cccccccccccccccccccccccccccccccccccccccccccccccccccccccccccccccc",
                "EC",
                1
        );

        when(repository.findByPublicKeyFingerprint(anyString()))
                .thenReturn(Optional.of(existing));

        IllegalArgumentException exception =
                assertThrows(
                        IllegalArgumentException.class,
                        () -> service.register(
                                "ANDROID-DEVICE-2",
                                publicKey
                        )
                );

        assertTrue(
                exception.getMessage()
                        .contains("another device")
        );

        verify(repository, never())
                .save(any(DeviceKey.class));
    }

    @Test
    void invalidBase64IsRejected() {

        assertThrows(
                IllegalArgumentException.class,
                () -> service.register(
                        "ANDROID-DEVICE-1",
                        "NOT-VALID-BASE64%%%"
                )
        );

        verifyNoInteractions(repository);
    }

    @Test
    void blankDeviceIdIsRejected() throws Exception {

        String publicKey = newEcPublicKeyBase64();

        assertThrows(
                IllegalArgumentException.class,
                () -> service.register(
                        "   ",
                        publicKey
                )
        );

        verifyNoInteractions(repository);
    }

    private String newEcPublicKeyBase64() throws Exception {

        KeyPairGenerator generator =
                KeyPairGenerator.getInstance("EC");

        generator.initialize(
                new ECGenParameterSpec("secp256r1")
        );

        return Base64
                .getEncoder()
                .encodeToString(
                        generator
                                .generateKeyPair()
                                .getPublic()
                                .getEncoded()
                );
    }
}
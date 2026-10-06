package com.frekans.backend.sos.controller;

import com.frekans.backend.device.entity.DeviceKey;
import com.frekans.backend.device.repository.DeviceKeyRepository;
import com.frekans.backend.security.signature.SosSignaturePayloadV1;
import com.frekans.backend.sos.entity.SosMessage;
import com.frekans.backend.sos.entity.SosType;
import com.frekans.backend.sos.repository.SosMessageRepository;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.MessageDigest;
import java.security.Signature;
import java.security.spec.ECGenParameterSpec;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class SignedSosHttpIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private DeviceKeyRepository deviceKeyRepository;

    @Autowired
    private SosMessageRepository sosMessageRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    /*
     * ---------------------------------------------------------
     * 1. SIGNATURE YOK
     * ---------------------------------------------------------
     *
     * Bean Validation HTTP request'i servis katmanina gelmeden
     * reddetmeli.
     */
    @Test
    void unsignedSosIsRejectedAndNotStored() throws Exception {

        UUID messageId = UUID.randomUUID();

        String json = """
                {
                  "messageId": "%s",
                  "originDeviceId": "ANDROID-UNSIGNED-%s",
                  "type": "%s",
                  "latitude": null,
                  "longitude": null,
                  "peopleCount": 1,
                  "batteryLevel": 50,
                  "note": "UNSIGNED TEST",
                  "createdAt": "%s"
                }
                """.formatted(
                messageId,
                UUID.randomUUID(),
                firstSosType(),
                Instant.now()
                        .truncatedTo(ChronoUnit.MILLIS)
        );

        mockMvc.perform(
                        post("/api/sos")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json)
                )
                .andExpect(status().isBadRequest());

        assertTrue(
                sosMessageRepository
                        .findByMessageId(messageId)
                        .isEmpty()
        );
    }

    /*
     * ---------------------------------------------------------
     * 2. DEVICE KAYITLI AMA SIGNATURE BASKA PRIVATE KEY'DEN
     * ---------------------------------------------------------
     */
    @Test
    void signatureFromWrongKeyIsRejectedAndNotStored()
            throws Exception {

        KeyPair registeredPair = newKeyPair();
        KeyPair attackerPair = newKeyPair();

        String deviceId =
                "ANDROID-HTTP-" + UUID.randomUUID();

        registerKey(
                deviceId,
                registeredPair,
                1
        );

        SosSignaturePayloadV1.Payload payload =
                newPayload(deviceId);

        String attackerSignature =
                sign(payload, attackerPair);

        String json =
                toJson(
                        payload,
                        1,
                        1,
                        attackerSignature
                );

        mockMvc.perform(
                        post("/api/sos")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json)
                )
                .andExpect(status().isUnauthorized());

        assertTrue(
                sosMessageRepository
                        .findByMessageId(
                                payload.messageId()
                        )
                        .isEmpty()
        );
    }

    /*
     * ---------------------------------------------------------
     * 3. IMZA DOGRU PAYLOAD ICIN URETILDI,
     *    AMA HTTP'DE ICERIK SONRADAN DEGISTIRILDI
     * ---------------------------------------------------------
     */
    @Test
    void modifiedPayloadAfterSigningIsRejected()
            throws Exception {

        KeyPair keyPair = newKeyPair();

        String deviceId =
                "ANDROID-HTTP-" + UUID.randomUUID();

        registerKey(
                deviceId,
                keyPair,
                1
        );

        SosSignaturePayloadV1.Payload original =
                newPayload(deviceId);

        String signature =
                sign(original, keyPair);

        SosSignaturePayloadV1.Payload tampered =
                new SosSignaturePayloadV1.Payload(
                        original.messageId(),
                        original.originDeviceId(),
                        original.type(),
                        original.latitude(),
                        original.longitude(),

                        // Manipulasyon:
                        original.peopleCount() + 1,

                        original.batteryLevel(),
                        original.note(),
                        original.createdAt(),
                        original.expiresAt(),
                        original.priority(),
                        original.maxHopCount()
                );

        String json =
                toJson(
                        tampered,
                        1,
                        1,
                        signature
                );

        mockMvc.perform(
                        post("/api/sos")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json)
                )
                .andExpect(status().isUnauthorized());

        assertTrue(
                sosMessageRepository
                        .findByMessageId(
                                original.messageId()
                        )
                        .isEmpty()
        );
    }

    /*
     * ---------------------------------------------------------
     * 4. GERCEK IMZA:
     *
     * İlk POST  -> 201
     * Duplicate -> 200
     *
     * DB:
     * signature_verified = TRUE
     * tek satir
     * ---------------------------------------------------------
     */
    @Test
    void validSignedSosIsCreatedAndDuplicateRemainsIdempotent()
            throws Exception {

        KeyPair keyPair = newKeyPair();

        String deviceId =
                "ANDROID-HTTP-" + UUID.randomUUID();

        registerKey(
                deviceId,
                keyPair,
                1
        );

        SosSignaturePayloadV1.Payload payload =
                newPayload(deviceId);

        String signature =
                sign(payload, keyPair);

        String json =
                toJson(
                        payload,
                        1,
                        1,
                        signature
                );

        // İlk gönderim
        mockMvc.perform(
                        post("/api/sos")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json)
                )
                .andExpect(status().isCreated());

        SosMessage stored =
                sosMessageRepository
                        .findByMessageId(
                                payload.messageId()
                        )
                        .orElseThrow();

        assertEquals(
                Boolean.TRUE,
                stored.getSignatureVerified()
        );

        assertNotNull(
                stored.getSignatureVerifiedAt()
        );

        assertEquals(
                1,
                stored.getKeyVersion()
        );

        assertEquals(
                Short.valueOf((short) 1),
                stored.getSignatureVersion()
        );

        assertEquals(
                signature,
                stored.getSignature()
        );

        assertEquals(
                payload.expiresAt(),
                stored.getExpiresAt()
        );

        assertEquals(
                payload.priority(),
                stored.getPriority()
        );

        assertEquals(
                payload.maxHopCount(),
                stored.getMaxHopCount()
        );

        assertEquals(
                payload.note(),
                stored.getNote()
        );

        // Ayni signed SOS tekrar geliyor.
        mockMvc.perform(
                        post("/api/sos")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json)
                )
                .andExpect(status().isOk());

        Long count =
                jdbcTemplate.queryForObject(
                        """
                        SELECT COUNT(*)
                        FROM sos_messages
                        WHERE message_id = ?
                        """,
                        Long.class,
                        payload.messageId()
                );

        assertEquals(
                1L,
                count
        );
    }

    // =========================================================
    // TEST HELPERS
    // =========================================================

    private SosSignaturePayloadV1.Payload newPayload(
            String deviceId
    ) {

        Instant createdAt =
                Instant.now()
                        .truncatedTo(
                                ChronoUnit.MILLIS
                        );

        Instant expiresAt =
                createdAt.plus(
                        30,
                        ChronoUnit.MINUTES
                );

        return new SosSignaturePayloadV1.Payload(
                UUID.randomUUID(),
                deviceId,
                firstSosType(),
                null,
                null,
                1,
                50,
                "SIGNED HTTP TEST",
                createdAt,
                expiresAt,
                "CRITICAL",
                15
        );
    }

    private String firstSosType() {
        return SosType.values()[0].name();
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

    private void registerKey(
            String deviceId,
            KeyPair keyPair,
            int version
    ) throws Exception {

        byte[] publicKeyBytes =
                keyPair.getPublic()
                        .getEncoded();

        String publicKeyBase64 =
                Base64.getEncoder()
                        .encodeToString(
                                publicKeyBytes
                        );

        String fingerprint =
                HexFormat.of()
                        .formatHex(
                                MessageDigest
                                        .getInstance(
                                                "SHA-256"
                                        )
                                        .digest(
                                                publicKeyBytes
                                        )
                        );

        DeviceKey key =
                new DeviceKey(
                        deviceId,
                        publicKeyBase64,
                        fingerprint,
                        "EC",
                        version
                );

        deviceKeyRepository.saveAndFlush(key);
    }

    private String sign(
            SosSignaturePayloadV1.Payload payload,
            KeyPair keyPair
    ) throws Exception {

        byte[] canonical =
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

        signer.update(canonical);

        return Base64
                .getEncoder()
                .encodeToString(
                        signer.sign()
                );
    }

    private String toJson(
            SosSignaturePayloadV1.Payload payload,
            int keyVersion,
            int signatureVersion,
            String signature
    ) {

        return """
                {
                  "messageId": "%s",
                  "originDeviceId": "%s",
                  "type": "%s",
                  "latitude": %s,
                  "longitude": %s,
                  "peopleCount": %d,
                  "batteryLevel": %d,
                  "note": %s,
                  "createdAt": "%s",
                  "keyVersion": %d,
                  "signatureVersion": %d,
                  "signature": "%s",
                  "expiresAt": "%s",
                  "priority": "%s",
                  "maxHopCount": %d
                }
                """.formatted(
                payload.messageId(),
                escape(payload.originDeviceId()),
                escape(payload.type()),
                jsonDouble(payload.latitude()),
                jsonDouble(payload.longitude()),
                payload.peopleCount(),
                payload.batteryLevel(),
                jsonString(payload.note()),
                payload.createdAt(),
                keyVersion,
                signatureVersion,
                escape(signature),
                payload.expiresAt(),
                escape(payload.priority()),
                payload.maxHopCount()
        );
    }

    private String jsonDouble(Double value) {
        return value == null
                ? "null"
                : value.toString();
    }

    private String jsonString(String value) {
        return value == null
                ? "null"
                : "\"" + escape(value) + "\"";
    }

    private String escape(String value) {
        return value
                .replace("\\", "\\\\")
                .replace("\"", "\\\"");
    }
}
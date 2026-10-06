package com.frekans.backend.security.signature;

import org.junit.jupiter.api.Test;

import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SosSignaturePayloadV1Test {

    private static final String EXPECTED_SHA256 =
            "3e1f608d727c2657800751786c06a42c713864a043aa21f4499f22a2c082eeee";

    @Test
    void matchesAndroidGoldenVector() throws Exception {

        var payload = new SosSignaturePayloadV1.Payload(
                UUID.fromString(
                        "12345678-1234-4234-8234-123456789abc"
                ),
                "ANDROID-TEST-DEVICE",
                "OTHER",
                36.8,
                34.6,
                1,
                50,
                "TEST|ONLY",
                Instant.parse("2026-09-16T08:00:00.123Z"),
                Instant.parse("2026-09-18T08:00:00.123Z"),
                "CRITICAL",
                15
        );

        byte[] bytes = SosSignaturePayloadV1.encode(payload);

        byte[] digest = MessageDigest
                .getInstance("SHA-256")
                .digest(bytes);

        String actualSha256 = HexFormat
                .of()
                .formatHex(digest);

        assertEquals(170, bytes.length);
        assertEquals(EXPECTED_SHA256, actualSha256);

        System.out.println(
                "ANDROID_JAVA_VECTOR_MATCH=true"
        );

        System.out.println(
                "PAYLOAD_BYTES=" + bytes.length
        );

        System.out.println(
                "SHA256=" + actualSha256
        );
    }
}
package com.frekans.backend.security.signature;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public final class SosSignaturePayloadV1 {

    private static final String DOMAIN =
            "RELQOR:SOS:SIGNATURE:V1";

    private SosSignaturePayloadV1() {
    }

    public record Payload(
            UUID messageId,
            String originDeviceId,
            String type,
            Double latitude,
            Double longitude,
            int peopleCount,
            int batteryLevel,
            String note,
            Instant createdAt,
            Instant expiresAt,
            String priority,
            int maxHopCount
    ) {
    }

    public static byte[] encode(Payload payload) {

        Objects.requireNonNull(payload, "payload");

        try (
                ByteArrayOutputStream buffer =
                        new ByteArrayOutputStream();

                DataOutputStream out =
                        new DataOutputStream(buffer)
        ) {

            writeUtf8(out, DOMAIN);

            writeUtf8(
                    out,
                    Objects.requireNonNull(payload.messageId()).toString()
            );

            writeUtf8(out, payload.originDeviceId());
            writeUtf8(out, payload.type());

            writeNullableDouble(out, payload.latitude());
            writeNullableDouble(out, payload.longitude());

            out.writeInt(payload.peopleCount());
            out.writeInt(payload.batteryLevel());

            writeNullableUtf8(out, payload.note());

            writeInstant(out, payload.createdAt());
            writeInstant(out, payload.expiresAt());

            writeUtf8(out, payload.priority());
            out.writeInt(payload.maxHopCount());

            out.flush();

            return buffer.toByteArray();

        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    private static void writeUtf8(
            DataOutputStream out,
            String value
    ) throws IOException {

        byte[] bytes = Objects.requireNonNull(value)
                .getBytes(StandardCharsets.UTF_8);

        out.writeInt(bytes.length);
        out.write(bytes);
    }

    private static void writeNullableUtf8(
            DataOutputStream out,
            String value
    ) throws IOException {

        if (value == null) {
            out.writeInt(-1);
            return;
        }

        writeUtf8(out, value);
    }

    private static void writeNullableDouble(
            DataOutputStream out,
            Double value
    ) throws IOException {

        if (value == null) {
            out.writeBoolean(false);
            return;
        }

        if (!Double.isFinite(value)) {
            throw new IllegalArgumentException(
                    "Coordinates must be finite"
            );
        }

        out.writeBoolean(true);
        out.writeLong(Double.doubleToLongBits(value));
    }

    private static void writeInstant(
            DataOutputStream out,
            Instant instant
    ) throws IOException {

        Objects.requireNonNull(instant);

        if (instant.getNano() % 1_000_000 != 0) {
            throw new IllegalArgumentException(
                    "Timestamp must have millisecond precision"
            );
        }

        out.writeLong(instant.toEpochMilli());
    }
}
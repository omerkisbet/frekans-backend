package com.frekans.backend.security.signature;

import com.frekans.backend.device.entity.DeviceKey;
import com.frekans.backend.device.entity.DeviceKeyStatus;
import com.frekans.backend.device.repository.DeviceKeyRepository;
import org.springframework.stereotype.Service;

import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;

@Service
public class SosSignatureVerificationService {

    private static final String SIGNATURE_ALGORITHM =
            "SHA256withECDSA";

    private final DeviceKeyRepository deviceKeyRepository;

    public SosSignatureVerificationService(
            DeviceKeyRepository deviceKeyRepository
    ) {
        this.deviceKeyRepository = deviceKeyRepository;
    }

    public void verifyOrThrow(
            String deviceId,
            Integer keyVersion,
            SosSignaturePayloadV1.Payload payload,
            String signatureBase64
    ) {

        if (deviceId == null || deviceId.isBlank()) {
            throw new SosSignatureException(
                    "deviceId is required"
            );
        }

        if (keyVersion == null || keyVersion <= 0) {
            throw new SosSignatureException(
                    "Valid keyVersion is required"
            );
        }

        if (payload == null) {
            throw new SosSignatureException(
                    "Signed payload is required"
            );
        }

        if (!deviceId.equals(payload.originDeviceId())) {
            throw new SosSignatureException(
                    "Device identity does not match signed payload"
            );
        }

        if (signatureBase64 == null ||
                signatureBase64.isBlank()) {
            throw new SosSignatureException(
                    "SOS signature is required"
            );
        }

        DeviceKey deviceKey = deviceKeyRepository
                .findByDeviceIdAndKeyVersion(
                        deviceId,
                        keyVersion
                )
                .orElseThrow(() ->
                        new SosSignatureException(
                                "Signing key is not registered"
                        )
                );

        if (deviceKey.getStatus() !=
                DeviceKeyStatus.ACTIVE) {

            throw new SosSignatureException(
                    "Signing key is not active"
            );
        }

        PublicKey publicKey =
                decodePublicKey(
                        deviceKey.getPublicKeyBase64()
                );

        byte[] signatureBytes =
                decodeSignature(signatureBase64);

        byte[] canonicalPayload =
                SosSignaturePayloadV1.encode(payload);

        boolean valid = verifySignature(
                publicKey,
                canonicalPayload,
                signatureBytes
        );

        if (!valid) {
            throw new SosSignatureException(
                    "Invalid SOS signature"
            );
        }
    }

    private PublicKey decodePublicKey(
            String publicKeyBase64
    ) {
        try {
            byte[] encoded =
                    Base64.getDecoder()
                            .decode(publicKeyBase64);

            return KeyFactory
                    .getInstance("EC")
                    .generatePublic(
                            new X509EncodedKeySpec(
                                    encoded
                            )
                    );

        } catch (Exception exception) {
            throw new SosSignatureException(
                    "Registered public key is invalid",
                    exception
            );
        }
    }

    private byte[] decodeSignature(
            String signatureBase64
    ) {
        try {
            return Base64
                    .getDecoder()
                    .decode(signatureBase64);

        } catch (IllegalArgumentException exception) {
            throw new SosSignatureException(
                    "SOS signature is not valid Base64",
                    exception
            );
        }
    }

    private boolean verifySignature(
            PublicKey publicKey,
            byte[] payload,
            byte[] signatureBytes
    ) {
        try {
            Signature verifier =
                    Signature.getInstance(
                            SIGNATURE_ALGORITHM
                    );

            verifier.initVerify(publicKey);
            verifier.update(payload);

            return verifier.verify(
                    signatureBytes
            );

        } catch (Exception exception) {
            throw new SosSignatureException(
                    "SOS signature verification failed",
                    exception
            );
        }
    }
}
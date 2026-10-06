package com.frekans.backend.device.entity;

import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(
        name = "device_keys",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_device_keys_device_version",
                        columnNames = {"device_id", "key_version"}
                ),
                @UniqueConstraint(
                        name = "uk_device_keys_fingerprint",
                        columnNames = "public_key_fingerprint"
                )
        }
)
public class DeviceKey {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(
            name = "device_id",
            nullable = false,
            length = 100,
            updatable = false
    )
    private String deviceId;

    @Column(
            name = "public_key_base64",
            nullable = false,
            columnDefinition = "TEXT",
            updatable = false
    )
    private String publicKeyBase64;

    @Column(
            name = "public_key_fingerprint",
            nullable = false,
            length = 64,
            updatable = false
    )
    private String publicKeyFingerprint;

    @Column(
            name = "key_algorithm",
            nullable = false,
            length = 30,
            updatable = false
    )
    private String keyAlgorithm;

    @Column(
            name = "key_version",
            nullable = false,
            updatable = false
    )
    private Integer keyVersion;

    @Enumerated(EnumType.STRING)
    @Column(
            name = "status",
            nullable = false,
            length = 20
    )
    private DeviceKeyStatus status;

    @Column(
            name = "created_at",
            nullable = false,
            updatable = false
    )
    private Instant createdAt;

    @Column(name = "revoked_at")
    private Instant revokedAt;

    protected DeviceKey() {
    }

    public DeviceKey(
            String deviceId,
            String publicKeyBase64,
            String publicKeyFingerprint,
            String keyAlgorithm,
            Integer keyVersion
    ) {
        this.deviceId = deviceId;
        this.publicKeyBase64 = publicKeyBase64;
        this.publicKeyFingerprint = publicKeyFingerprint;
        this.keyAlgorithm = keyAlgorithm;
        this.keyVersion = keyVersion;
        this.status = DeviceKeyStatus.ACTIVE;
        this.createdAt = Instant.now();
        this.revokedAt = null;
    }

    public void revoke() {
        if (status == DeviceKeyStatus.REVOKED) {
            return;
        }

        this.status = DeviceKeyStatus.REVOKED;
        this.revokedAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public String getDeviceId() {
        return deviceId;
    }

    public String getPublicKeyBase64() {
        return publicKeyBase64;
    }

    public String getPublicKeyFingerprint() {
        return publicKeyFingerprint;
    }

    public String getKeyAlgorithm() {
        return keyAlgorithm;
    }

    public Integer getKeyVersion() {
        return keyVersion;
    }

    public DeviceKeyStatus getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getRevokedAt() {
        return revokedAt;
    }
}
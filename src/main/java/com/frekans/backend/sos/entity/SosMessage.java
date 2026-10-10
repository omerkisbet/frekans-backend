package com.frekans.backend.sos.entity;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(
        name = "sos_messages",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_sos_messages_message_id",
                        columnNames = "message_id"
                )
        }
)
public class SosMessage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "message_id", nullable = false, updatable = false)
    private UUID messageId;

    @Column(name = "origin_device_id", nullable = false, length = 100, updatable = false)
    private String originDeviceId;

    @Enumerated(EnumType.STRING)
    @Column(name = "sos_type", nullable = false, length = 30)
    private SosType type;

    @Column(name = "latitude")
    private Double latitude;

    @Column(name = "longitude")
    private Double longitude;

    @Column(name = "people_count", nullable = false)
    private Integer peopleCount;

    @Column(name = "battery_level", nullable = false)
    private Integer batteryLevel;

    @Column(name = "note", length = 160)
    private String note;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "received_at", nullable = false, updatable = false)
    private Instant receivedAt;

    @Column(name = "province_code")
    private Short provinceCode;

    @Column(name = "key_version")
    private Integer keyVersion;

    @Column(name = "signature_version")
    private Short signatureVersion;

    @Column(name = "signature", columnDefinition = "TEXT")
    private String signature;

    @Column(name = "expires_at")
    private Instant expiresAt;

    @Column(name = "priority", length = 30)
    private String priority;

    @Column(name = "max_hop_count")
    private Integer maxHopCount;

    @Column(name = "signature_verified", nullable = false)
    private Boolean signatureVerified = false;

    @Column(name = "signature_verified_at")
    private Instant signatureVerifiedAt;
    @Column(name = "incident_id")
    private UUID incidentId;

    @Enumerated(EnumType.STRING)
    @Column(name = "trigger_type", length = 40)
    private SosTriggerType triggerType;

    @Enumerated(EnumType.STRING)
    @Column(name = "safety_status", length = 30)
    private SafetyStatus safetyStatus;

    protected SosMessage() {
    }

    public SosMessage(
            UUID messageId,
            String originDeviceId,
            SosType type,
            Double latitude,
            Double longitude,
            Integer peopleCount,
            Integer batteryLevel,
            String note,
            Instant createdAt

    ) {
        this.messageId = messageId;
        this.originDeviceId = originDeviceId;
        this.type = type;
        this.latitude = latitude;
        this.longitude = longitude;
        this.peopleCount = peopleCount;
        this.batteryLevel = batteryLevel;
        this.note = note;
        this.createdAt = createdAt;
        this.receivedAt = Instant.now();


    }

    public Long getId() {
        return id;
    }

    public UUID getMessageId() {
        return messageId;
    }

    public String getOriginDeviceId() {
        return originDeviceId;
    }

    public SosType getType() {
        return type;
    }

    public Double getLatitude() {
        return latitude;
    }

    public Double getLongitude() {
        return longitude;
    }

    public Integer getPeopleCount() {
        return peopleCount;
    }

    public Integer getBatteryLevel() {
        return batteryLevel;
    }

    public String getMessage() {
        return note;
    }

    public String getNote() {
        return note;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getReceivedAt() {
        return receivedAt;
    }

    public Short getProvinceCode() {
        return provinceCode;
    }

    public void setProvinceCode(Short provinceCode) {
        this.provinceCode = provinceCode;
    }

    public Integer getKeyVersion() {
        return keyVersion;
    }

    public Short getSignatureVersion() {
        return signatureVersion;
    }

    public String getSignature() {
        return signature;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public String getPriority() {
        return priority;
    }

    public Integer getMaxHopCount() {
        return maxHopCount;
    }

    public Boolean getSignatureVerified() {
        return signatureVerified;
    }

    public Instant getSignatureVerifiedAt() {
        return signatureVerifiedAt;
    }
    public UUID getIncidentId() {
        return incidentId;
    }

    public SosTriggerType getTriggerType() {
        return triggerType;
    }

    public SafetyStatus getSafetyStatus() {
        return safetyStatus;
    }
}
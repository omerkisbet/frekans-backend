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

    @Column(name = "latitude", nullable = false)
    private Double latitude;

    @Column(name = "longitude", nullable = false)
    private Double longitude;

    @Column(name = "people_count", nullable = false)
    private Integer peopleCount;

    @Column(name = "battery_level", nullable = false)
    private Integer batteryLevel;
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
    @Column(name = "received_at", nullable = false, updatable = false)
    private Instant receivedAt;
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
            Instant createdAt
    )
    {
        this.messageId = messageId;
        this.originDeviceId = originDeviceId;
        this.type = type;
        this.latitude = latitude;
        this.longitude = longitude;
        this.peopleCount = peopleCount;
        this.batteryLevel = batteryLevel;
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
    public Instant getCreatedAt() {
        return createdAt;
    }
    public Instant getReceivedAt() {
        return receivedAt;

    }
}
package com.frekans.backend.sos.entity;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(
        name = "relay_events",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_relay_events_event_id",
                        columnNames = "event_id"
                )
        }
)
public class RelayEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(
            name = "event_id",
            nullable = false,
            updatable = false
    )
    private UUID eventId;

    @Column(
            name = "message_id"
    )
    private UUID messageId;

    @Column(
            name = "device_id",
            nullable = false,
            length = 100
    )
    private String deviceId;

    @Enumerated(EnumType.STRING)
    @Column(
            name = "event_type",
            nullable = false,
            length = 40
    )
    private EventType eventType;

    @Column(name = "hop_count")
    private Integer hopCount;

    @Column(name = "copy_count")
    private Integer copyCount;

    @Column(name = "payload_size_bytes")
    private Integer payloadSizeBytes;

    @Column(name = "battery_level")
    private Integer batteryLevel;

    @Column(name = "latency_ms")
    private Long latencyMs;

    @Column(
            name = "created_at",
            nullable = false,
            updatable = false
    )
    private Instant createdAt;

    @Column(
            name = "received_at",
            nullable = false,
            updatable = false
    )
    private Instant receivedAt;

    protected RelayEvent() {
    }

    public RelayEvent(
            UUID eventId,
            UUID messageId,
            String deviceId,
            EventType eventType,
            Integer hopCount,
            Integer copyCount,
            Integer payloadSizeBytes,
            Integer batteryLevel,
            Long latencyMs,
            Instant createdAt
    ) {
        this.eventId = eventId;
        this.messageId = messageId;
        this.deviceId = deviceId;
        this.eventType = eventType;
        this.hopCount = hopCount;
        this.copyCount = copyCount;
        this.payloadSizeBytes = payloadSizeBytes;
        this.batteryLevel = batteryLevel;
        this.latencyMs = latencyMs;
        this.createdAt = createdAt;

        this.receivedAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public UUID getEventId() {
        return eventId;
    }

    public UUID getMessageId() {
        return messageId;
    }

    public String getDeviceId() {
        return deviceId;
    }

    public EventType getEventType() {
        return eventType;
    }

    public Integer getHopCount() {
        return hopCount;
    }

    public Integer getCopyCount() {
        return copyCount;
    }

    public Integer getPayloadSizeBytes() {
        return payloadSizeBytes;
    }

    public Integer getBatteryLevel() {
        return batteryLevel;
    }

    public Long getLatencyMs() {
        return latencyMs;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getReceivedAt() {
        return receivedAt;
    }
}
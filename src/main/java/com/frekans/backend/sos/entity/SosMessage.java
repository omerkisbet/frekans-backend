package com.frekans.backend.sos.entity;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "sos_messages", uniqueConstraints = {@UniqueConstraint(name = "uk_sos_messages_message_id", columnNames = "message_id"
                )
        }
)
public class SosMessage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "message_id", nullable = false, updatable = false)
    private UUID messageId;
    @Column(name ="origin_device_id", nullable =false, length =100, updatable =false)
    private String originDeviceId;

    @Enumerated(EnumType.STRING)
    @Column(name ="sos_type", nullable =false, length =30)
    private SosType type;
    @Column(name ="latitude")
    private Double latitude;
    @Column(name ="longitude")
    private Double longitude;

    @Column(name = "people_count", nullable =false)
    private Integer peopleCount;

    @Column(name = "battery_level", nullable =false)
    private Integer batteryLevel;
    @Column(name ="note", length =160)
    private String note;
    @Column(name = "created_at", nullable =false, updatable =false)
    private Instant createdAt;
    @Column(name = "received_at", nullable =false, updatable =false)
    private Instant receivedAt;
    @Column(name ="province_code")
    private Short provinceCode;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable =false, length =20)
    private SosStatus status;
    @Column(name = "resolved_at")
    private Instant resolvedAt;
    @Column(name = "updated_at", nullable =false)
    private Instant updatedAt;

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
        this.note =note;

        //a newly created sos always starts its lifecycle as an open operational incident
        this.status =SosStatus.ACTIVE;
        this.resolvedAt =null;
        this.updatedAt =this.receivedAt;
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
    public String getMessage(){
        return note;

    }
    public Instant getCreatedAt() {
        return createdAt;
    }
    public Instant getReceivedAt() {
        return receivedAt;

    }
    public Short getProvinceCode(){
        return provinceCode;
    }
    public void setProvinceCode(Short provinceCode) {
        this.provinceCode = provinceCode;
    }
    public SosStatus getStatus(){
        return status;
    }
    public Instant getResolvedAt(){
        return resolvedAt;
    }
    public Instant getUpdatedAt(){
        return updatedAt;
    }

    //a sos can only be shown as a map marker when both coordinates are known
    public boolean hasKnownLocation(){
        return latitude !=null &&longitude !=null;
    }

    /**
     * ACTIVE -> RESOLVED gecisi. RESOLVED -> RESOLVED idempotent no-op'tur ve
     * ilk cozum zamani korunur. Bu MVP'de reopen (RESOLVED -> ACTIVE) yoktur.
     *
     * @return true only when this call performed the actual transition
     */
    public boolean resolve(Instant resolvedAt) {
        if (this.status ==SosStatus.RESOLVED) {
            return false;
        }
        this.status =SosStatus.RESOLVED;
        this.resolvedAt =resolvedAt;
        this.updatedAt =resolvedAt;
        return true;
    }

}
CREATE TABLE relay_events
(
    id                 BIGSERIAL PRIMARY KEY,

    event_id           UUID                     NOT NULL,
    message_id         UUID,
    device_id          VARCHAR(100)             NOT NULL,
    event_type         VARCHAR(40)              NOT NULL,

    hop_count          INTEGER,
    copy_count         INTEGER,
    payload_size_bytes INTEGER,
    battery_level      INTEGER,
    latency_ms         BIGINT,

    created_at         TIMESTAMP WITH TIME ZONE NOT NULL,
    received_at        TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uk_relay_events_event_id
        UNIQUE (event_id),

    CONSTRAINT chk_relay_events_hop_count
        CHECK (hop_count IS NULL OR hop_count >= 0),

    CONSTRAINT chk_relay_events_copy_count
        CHECK (copy_count IS NULL OR copy_count >= 1),

    CONSTRAINT chk_relay_events_payload_size
        CHECK (payload_size_bytes IS NULL OR payload_size_bytes >= 0),

    CONSTRAINT chk_relay_events_battery_level
        CHECK (
            battery_level IS NULL
                OR battery_level BETWEEN 0 AND 100
            ),

    CONSTRAINT chk_relay_events_latency
        CHECK (latency_ms IS NULL OR latency_ms >= 0),

    CONSTRAINT chk_relay_events_event_type
        CHECK (
            event_type IN (
                           'SOS_CREATED',
                           'PEER_CONNECTED',
                           'RELAY_SENT',
                           'RELAY_RECEIVED',
                           'SERVER_UPLOAD_STARTED',
                           'SERVER_DELIVERED',
                           'ACK_RECEIVED',
                           'RELAY_FAILED'
                )
            )
);

CREATE INDEX idx_relay_events_message_id
    ON relay_events (message_id);

CREATE INDEX idx_relay_events_device_id
    ON relay_events (device_id);

CREATE INDEX idx_relay_events_created_at
    ON relay_events (created_at);

CREATE INDEX idx_relay_events_message_created_at
    ON relay_events (message_id, created_at);
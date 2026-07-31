CREATE TABLE sos_messages
(
    id               BIGSERIAL PRIMARY KEY,
    message_id       UUID                     NOT NULL,
    origin_device_id VARCHAR(100)             NOT NULL,
    sos_type         VARCHAR(30)              NOT NULL,
    latitude         DOUBLE PRECISION         NOT NULL,
    longitude        DOUBLE PRECISION         NOT NULL,
    people_count     INTEGER                  NOT NULL,
    battery_level    INTEGER                  NOT NULL,
    created_at       TIMESTAMP WITH TIME ZONE NOT NULL,
    received_at      TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uk_sos_messages_message_id UNIQUE (message_id),
    CONSTRAINT chk_sos_messages_latitude
        CHECK (latitude BETWEEN -90 AND 90),
    CONSTRAINT chk_sos_messages_longitude
        CHECK (longitude BETWEEN -180 AND 180),
    CONSTRAINT chk_sos_messages_people_count
        CHECK (people_count BETWEEN 1 AND 1000),
    CONSTRAINT chk_sos_messages_battery_level
        CHECK (battery_level BETWEEN 0 AND 100)
);

CREATE INDEX idx_sos_messages_received_at
    ON sos_messages (received_at DESC);

CREATE INDEX idx_sos_messages_origin_device_id
    ON sos_messages (origin_device_id);
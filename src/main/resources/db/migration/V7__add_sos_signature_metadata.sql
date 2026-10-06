ALTER TABLE sos_messages
    ADD COLUMN key_version INTEGER,
    ADD COLUMN signature_version SMALLINT,
    ADD COLUMN signature TEXT,
    ADD COLUMN expires_at TIMESTAMP WITH TIME ZONE,
    ADD COLUMN priority VARCHAR(30),
    ADD COLUMN max_hop_count INTEGER,
    ADD COLUMN signature_verified BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN signature_verified_at TIMESTAMP WITH TIME ZONE;

ALTER TABLE sos_messages
    ADD CONSTRAINT chk_sos_messages_key_version
        CHECK (key_version IS NULL OR key_version > 0),

    ADD CONSTRAINT chk_sos_messages_signature_version
        CHECK (signature_version IS NULL OR signature_version > 0),

    ADD CONSTRAINT chk_sos_messages_max_hop_count
        CHECK (max_hop_count IS NULL OR max_hop_count > 0),

    ADD CONSTRAINT fk_sos_messages_device_key
        FOREIGN KEY (origin_device_id, key_version)
        REFERENCES device_keys (device_id, key_version);

CREATE INDEX idx_sos_messages_device_key
    ON sos_messages (origin_device_id, key_version);

CREATE INDEX idx_sos_messages_signature_verified
    ON sos_messages (signature_verified);
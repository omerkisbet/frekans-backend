CREATE TABLE device_keys
(
    id                     BIGSERIAL PRIMARY KEY,
    device_id              VARCHAR(100)             NOT NULL,
    public_key_base64      TEXT                     NOT NULL,
    public_key_fingerprint VARCHAR(64)              NOT NULL,
    key_algorithm          VARCHAR(30)              NOT NULL,
    key_version            INTEGER                  NOT NULL,
    status                 VARCHAR(20)              NOT NULL DEFAULT 'ACTIVE',
    created_at             TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    revoked_at             TIMESTAMP WITH TIME ZONE,

    CONSTRAINT uk_device_keys_device_version
        UNIQUE (device_id, key_version),

    CONSTRAINT uk_device_keys_fingerprint
        UNIQUE (public_key_fingerprint),

    CONSTRAINT chk_device_keys_key_version
        CHECK (key_version > 0),

    CONSTRAINT chk_device_keys_status
        CHECK (status IN ('ACTIVE', 'REVOKED')),

    CONSTRAINT chk_device_keys_revocation
        CHECK (
            (status = 'ACTIVE' AND revoked_at IS NULL)
            OR
            (status = 'REVOKED' AND revoked_at IS NOT NULL)
        )
);

CREATE INDEX idx_device_keys_device_id
    ON device_keys (device_id);

CREATE INDEX idx_device_keys_device_status
    ON device_keys (device_id, status);
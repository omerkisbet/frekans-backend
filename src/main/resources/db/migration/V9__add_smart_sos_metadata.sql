ALTER TABLE sos_messages
    ADD COLUMN incident_id UUID,
    ADD COLUMN trigger_type VARCHAR(40) NOT NULL DEFAULT 'MANUAL',
    ADD COLUMN safety_status VARCHAR(30) NOT NULL DEFAULT 'UNKNOWN';

ALTER TABLE sos_messages
    ADD CONSTRAINT chk_sos_messages_trigger_type
        CHECK (
            trigger_type IN (
                             'MANUAL',
                             'EARTHQUAKE_CHECKIN',
                             'NO_RESPONSE',
                             'SENSOR_TRIGGERED'
                )
            );

ALTER TABLE sos_messages
    ADD CONSTRAINT chk_sos_messages_safety_status
        CHECK (
            safety_status IN (
                              'UNKNOWN',
                              'SAFE',
                              'HELP_REQUESTED',
                              'NO_RESPONSE'
                )
            );

CREATE INDEX idx_sos_messages_incident_id
    ON sos_messages (incident_id);
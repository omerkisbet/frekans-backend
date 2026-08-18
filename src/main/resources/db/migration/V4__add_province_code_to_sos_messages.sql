ALTER TABLE sos_messages
ADD COLUMN province_code SMALLINT
    CHECK (
        province_code IS NULL
            OR province_code BETWEEN 1 AND 81
        );
CREATE INDEX idx_sos_messages_province_code
    ON sos_messages(province_code);

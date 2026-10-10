CREATE TABLE emergency_profiles (
    id BIGSERIAL PRIMARY KEY,

    device_id VARCHAR(100) NOT NULL UNIQUE,

    display_name VARCHAR(100),
    age_range VARCHAR(30),
    blood_group VARCHAR(20),

    allergies VARCHAR(500),
    critical_conditions VARCHAR(500),
    medications VARCHAR(500),
    mobility_constraints VARCHAR(500),
    emergency_note VARCHAR(1000),

    building VARCHAR(150),
    block VARCHAR(50),
    floor VARCHAR(50),
    room VARCHAR(100),

    visibility VARCHAR(30) NOT NULL DEFAULT 'AUTHORIZED',
    sharing_consent BOOLEAN NOT NULL DEFAULT FALSE,
    consent_updated_at TIMESTAMPTZ,

    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT chk_emergency_profile_visibility
        CHECK (
            visibility IN (
                'PUBLIC_EMERGENCY',
                'RELAY_ONLY',
                'AUTHORIZED'
            )
        ),

    CONSTRAINT chk_emergency_profile_consent
        CHECK (
            sharing_consent = FALSE
            OR consent_updated_at IS NOT NULL
        )
);

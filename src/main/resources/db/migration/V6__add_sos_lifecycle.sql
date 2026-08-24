-- SOS operasyonel yasam dongusu: ACTIVE -> RESOLVED
-- Forward-only migration. Mevcut satirlar silinmez; hepsi deterministik olarak ACTIVE olur.
-- V5 semasi cozum/kapanis bilgisi tasimadigi icin ACTIVE disinda bir strateji secilebilecek
-- veri yoktur; bu nedenle tum eski kayitlar acik operasyonel olay kabul edilir.

-- 1) Kolonlar once nullable eklenir ki mevcut satirlar reddedilmesin.
ALTER TABLE sos_messages
    ADD COLUMN status      VARCHAR(20),
    ADD COLUMN resolved_at TIMESTAMP WITH TIME ZONE,
    ADD COLUMN updated_at  TIMESTAMP WITH TIME ZONE;

-- 2) Mevcut veri deterministik sekilde doldurulur.
UPDATE sos_messages
SET status = 'ACTIVE'
WHERE status IS NULL;

-- Eski kayitlarda son operasyonel guncelleme, backend'e ulasma anidir.
UPDATE sos_messages
SET updated_at = received_at
WHERE updated_at IS NULL;

-- 3) Backfill sonrasi kisitlar uygulanir.
ALTER TABLE sos_messages
    ALTER COLUMN status SET DEFAULT 'ACTIVE',
    ALTER COLUMN status SET NOT NULL,
    ALTER COLUMN updated_at SET DEFAULT CURRENT_TIMESTAMP,
    ALTER COLUMN updated_at SET NOT NULL;

ALTER TABLE sos_messages
    ADD CONSTRAINT chk_sos_messages_status
        CHECK (status IN ('ACTIVE', 'RESOLVED'));

-- resolved_at yalnizca RESOLVED durumunda dolu olabilir.
ALTER TABLE sos_messages
    ADD CONSTRAINT chk_sos_messages_resolved_at
        CHECK (
            (status = 'RESOLVED' AND resolved_at IS NOT NULL)
                OR (status = 'ACTIVE' AND resolved_at IS NULL)
            );

-- 4) Aktif operasyon sorgulari icin indexler (harita, il yogunlugu, status+since filtresi).
-- Not: ayrica bir (status) indexi olusturulmaz; (status, received_at) bilesik indexi
-- status'un tek basina kullanildigi sorgulari da prefix olarak karsilar.
CREATE INDEX idx_sos_messages_status_received_at
    ON sos_messages (status, received_at DESC);

CREATE INDEX idx_sos_messages_status_province_code
    ON sos_messages (status, province_code);

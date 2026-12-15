-- A scan starts as DRAFT: the photo waits under drafts/{id} (no ObjectCreated trigger) until the user
-- has seen it and sends it. Sending moves it to uploads/{id}, which starts scan-processor.
ALTER TABLE scan DROP CONSTRAINT scan_status_chk;
ALTER TABLE scan ADD CONSTRAINT scan_status_chk CHECK (status IN
    ('DRAFT', 'PROCESSING', 'REJECTED_QUALITY', 'MATCHED', 'AMBIGUOUS', 'NOT_FOUND', 'CONFIRMED', 'ERROR'));

-- When the photo was sent to the analysis; the PROCESSING timeout counts from here, not from created_at.
ALTER TABLE scan ADD COLUMN submitted_at TIMESTAMPTZ DEFAULT now();
UPDATE scan SET submitted_at = created_at;
ALTER TABLE scan ADD CONSTRAINT scan_submitted_chk CHECK ((status = 'DRAFT') = (submitted_at IS NULL));

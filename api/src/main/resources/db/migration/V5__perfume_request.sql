-- A member's request to add a perfume the scan or the search couldn't find; an admin approves it
-- (the perfume is created in the catalog) or rejects it.
CREATE TABLE perfume_request (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id       BIGINT       NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    scan_id       UUID         REFERENCES scan (id) ON DELETE SET NULL,
    brand_name    VARCHAR(100) NOT NULL,
    perfume_name  VARCHAR(200) NOT NULL,
    concentration VARCHAR(30),
    note          TEXT,
    status        VARCHAR(10)  NOT NULL DEFAULT 'PENDING',
    admin_comment TEXT,
    perfume_id    BIGINT       REFERENCES perfume (id) ON DELETE SET NULL,
    reviewed_by   BIGINT       REFERENCES app_user (id) ON DELETE SET NULL,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    reviewed_at   TIMESTAMPTZ
);
CREATE INDEX perfume_request_status_idx ON perfume_request (status, created_at);
CREATE INDEX perfume_request_user_idx ON perfume_request (user_id, created_at DESC);

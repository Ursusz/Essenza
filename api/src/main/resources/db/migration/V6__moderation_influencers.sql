-- Reports of reviews and articles, reviewed by an admin (F-A01, F-A02).
CREATE TABLE content_report (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    reporter_id BIGINT       NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    target_type VARCHAR(10)  NOT NULL,  -- REVIEW or ARTICLE
    target_id   BIGINT       NOT NULL,
    reason      VARCHAR(300),
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    resolved_at TIMESTAMPTZ,
    CONSTRAINT content_report_uq UNIQUE (reporter_id, target_type, target_id)
);
CREATE INDEX content_report_open_idx ON content_report (target_type, target_id) WHERE resolved_at IS NULL;

-- Months whose ranking already chose the influencers (design report 3.5, step 12).
CREATE TABLE influencer_run (
    month  DATE        PRIMARY KEY,  -- first day of the ranked month
    ran_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- Authenticity checks don't exist yet (Sprint 5); the quest is re-activated together with them.
UPDATE quest SET active = FALSE WHERE code = 'WEEKLY_AUTH_2';

-- In-app notifications: admins learn about reports, perfume requests and the monthly ranking;
-- members get the confirmation of their reports and the admins' answers.
CREATE TABLE notification (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id    BIGINT      NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    type       VARCHAR(30) NOT NULL,
    title      VARCHAR(120) NOT NULL,
    body       TEXT        NOT NULL,
    link       VARCHAR(200),
    -- What the notification is about (REVIEW:42, REQUEST:7, MONTH:2026-11): repeated admin
    -- notifications about the same thing update the unread one instead of piling up.
    ref        VARCHAR(40),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    read_at    TIMESTAMPTZ
);
CREATE INDEX notification_user_idx ON notification (user_id, created_at DESC);
CREATE INDEX notification_unread_idx ON notification (user_id) WHERE read_at IS NULL;
CREATE INDEX notification_ref_idx ON notification (type, ref) WHERE read_at IS NULL;

-- Engagement: the daily perfume guess, helpful votes on reviews and following other members.
-- Streaks, the weekly hunt and the notes atlas are derived from existing data (xp_event, scans, reviews).

CREATE TABLE guess_attempt (
    user_id    BIGINT      NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    day        DATE        NOT NULL,  -- Europe/Bucharest
    perfume_id BIGINT      NOT NULL,
    correct    BOOLEAN     NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT guess_attempt_pk PRIMARY KEY (user_id, day)
);

CREATE TABLE review_vote (
    review_id  BIGINT      NOT NULL REFERENCES review (id) ON DELETE CASCADE,
    user_id    BIGINT      NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT review_vote_pk PRIMARY KEY (review_id, user_id)
);

CREATE TABLE follow (
    follower_id BIGINT      NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    followee_id BIGINT      NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT follow_pk PRIMARY KEY (follower_id, followee_id)
);
CREATE INDEX follow_followee_idx ON follow (followee_id);

-- Badges with a metric computed by SQL (BadgeMetric) or granted by the feature itself (AWARDED).
INSERT INTO badge (code, name, description, metric, threshold) VALUES
    ('CURIOUS_NOSE',  'Nas curios',          '25 de note olfactive descoperite',              'NOTES_DISCOVERED', 25),
    ('FINE_NOSE',     'Nas fin',             '100 de note olfactive descoperite',             'NOTES_DISCOVERED', 100),
    ('ABSOLUTE_NOSE', 'Nas absolut',         '300 de note olfactive descoperite',             'NOTES_DISCOVERED', 300),
    ('STREAK_7',      'Flacără',             'O serie de 7 zile la rând',                     'AWARDED',          7),
    ('STREAK_30',     'De neoprit',          'O serie de 30 de zile la rând',                 'AWARDED',          30),
    ('HUNTER',        'Vânător',             'Toate cele 5 ținte ale unei vânători săptămânale', 'AWARDED',       5),
    ('DETECTIVE',     'Nas de detectiv',     '10 parfumuri ghicite în jocul zilei',           'GUESS_WINS',       10),
    ('HELPFUL',       'Recenzent util',      'Recenziile tale au primit 10 voturi „Utilă”',   'HELPFUL_VOTES',    10),
    ('TRUSTED',       'Critic de încredere', 'Recenziile tale au primit 50 de voturi „Utilă”', 'HELPFUL_VOTES',   50);
CREATE INDEX perfume_catalog_votes_idx ON perfume (catalog_votes DESC NULLS LAST);

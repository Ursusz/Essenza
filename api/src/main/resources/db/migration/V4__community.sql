-- Community and gamification (design report, 6.3 and 3.5). Business rules (rating ranges, article
-- sizes, daily limits) are enforced by the services; the keys below keep XP and badges idempotent.

CREATE TABLE review (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id    BIGINT       NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    perfume_id BIGINT       NOT NULL REFERENCES perfume (id) ON DELETE CASCADE,
    rating     SMALLINT     NOT NULL,
    longevity  SMALLINT     NOT NULL,
    seasons    TEXT[]       NOT NULL DEFAULT '{}',
    body       TEXT,
    photo_key  VARCHAR(255),
    status     VARCHAR(10)  NOT NULL DEFAULT 'VISIBLE',
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT review_user_perfume_uq UNIQUE (user_id, perfume_id)
);
CREATE INDEX review_perfume_idx ON review (perfume_id, created_at DESC);

CREATE TABLE wardrobe_item (
    user_id    BIGINT      NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    perfume_id BIGINT      NOT NULL REFERENCES perfume (id) ON DELETE CASCADE,
    status     VARCHAR(10) NOT NULL,
    added_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT wardrobe_item_pk PRIMARY KEY (user_id, perfume_id)
);

CREATE TABLE article (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    author_id  BIGINT       NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    kind       VARCHAR(20)  NOT NULL,
    season     VARCHAR(10),
    title      VARCHAR(200) NOT NULL,
    body       TEXT         NOT NULL,
    status     VARCHAR(10)  NOT NULL DEFAULT 'VISIBLE',
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX article_created_at_idx ON article (created_at DESC);

CREATE TABLE article_perfume (
    article_id BIGINT   NOT NULL REFERENCES article (id) ON DELETE CASCADE,
    perfume_id BIGINT   NOT NULL REFERENCES perfume (id) ON DELETE CASCADE,
    position   SMALLINT NOT NULL,
    CONSTRAINT article_perfume_pk PRIMARY KEY (article_id, perfume_id)
);

-- Append-only XP journal: level, badges, leaderboards and quest progress are derived from it.
CREATE TABLE xp_event (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id    BIGINT      NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    type       VARCHAR(30) NOT NULL,
    ref_type   VARCHAR(30) NOT NULL,
    ref_id     BIGINT      NOT NULL,
    points     INTEGER     NOT NULL,
    local_day  DATE        NOT NULL,  -- calendar day in Europe/Bucharest, computed by the API
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
-- Idempotency (step 6): one event per reference, except SCAN_CONFIRM which is once per perfume and day.
CREATE UNIQUE INDEX xp_event_ref_uq ON xp_event (user_id, type, ref_type, ref_id) WHERE type <> 'SCAN_CONFIRM';
CREATE UNIQUE INDEX xp_event_scan_confirm_uq ON xp_event (user_id, ref_id, local_day) WHERE type = 'SCAN_CONFIRM';
CREATE INDEX xp_event_created_user_idx ON xp_event (created_at, user_id);
CREATE INDEX xp_event_user_type_day_idx ON xp_event (user_id, type, local_day);

CREATE TABLE badge (
    code        VARCHAR(30)  PRIMARY KEY,
    name        VARCHAR(60)  NOT NULL,
    description VARCHAR(200) NOT NULL,
    metric      VARCHAR(40)  NOT NULL,
    threshold   INTEGER      NOT NULL
);

CREATE TABLE user_badge (
    user_id    BIGINT      NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    badge_code VARCHAR(30) NOT NULL REFERENCES badge (code),
    awarded_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT user_badge_pk PRIMARY KEY (user_id, badge_code)
);

CREATE TABLE quest (
    code       VARCHAR(30)  PRIMARY KEY,
    title      VARCHAR(100) NOT NULL,
    period     VARCHAR(10)  NOT NULL,  -- DAILY or WEEKLY
    event_type VARCHAR(30)  NOT NULL,
    target     INTEGER      NOT NULL,
    reward_xp  INTEGER      NOT NULL,
    active     BOOLEAN      NOT NULL DEFAULT TRUE
);

CREATE TABLE quest_progress (
    id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id      BIGINT      NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    quest_code   VARCHAR(30) NOT NULL REFERENCES quest (code),
    period_start DATE        NOT NULL,
    progress     INTEGER     NOT NULL DEFAULT 0,
    completed_at TIMESTAMPTZ,
    CONSTRAINT quest_progress_uq UNIQUE (user_id, quest_code, period_start)
);

-- Initial badges (Table 3.4) and system quests (3.5, step 13).
INSERT INTO badge (code, name, description, metric, threshold) VALUES
    ('FIRST_SNIFF',  'First Sniff',  'Prima recenzie scrisă',                  'REVIEW_COUNT',                1),
    ('MASTER_NOSE',  'Master Nose',  '25 de recenzii scrise',                  'REVIEW_COUNT',               25),
    ('COLLECTOR',    'Collector',    '5 parfumuri deținute în garderobă',      'WARDROBE_OWNED_COUNT',        5),
    ('FAKE_BUSTER',  'Fake Buster',  '5 verificări de autenticitate',          'AUTH_CHECK_COUNT',            5),
    ('FIRST_SCAN',   'Prima scanare', 'Prima scanare confirmată',              'SCAN_CONFIRMED_COUNT',        1),
    ('EXPLORER',     'Explorer',     '10 parfumuri diferite scanate',          'DISTINCT_PERFUMES_CONFIRMED', 10),
    ('BRAND_HUNTER', 'Brand Hunter', 'Parfumuri de 5 branduri diferite scanate', 'DISTINCT_BRANDS_CONFIRMED', 5);

INSERT INTO quest (code, title, period, event_type, target, reward_xp) VALUES
    ('DAILY_SCAN_3',        'Scanează 3 parfumuri',        'DAILY',  'SCAN_CONFIRM',     3, 10),
    ('WEEKLY_SCAN_10',      'Scanează 10 parfumuri',       'WEEKLY', 'SCAN_CONFIRM',    10, 30),
    ('WEEKLY_PHOTO_REVIEW', 'Scrie o recenzie cu poză',    'WEEKLY', 'REVIEW_PHOTO',     1, 15),
    ('WEEKLY_AUTH_2',       'Verifică 2 parfumuri',        'WEEKLY', 'AUTH_CHECK_DONE',  2, 15);

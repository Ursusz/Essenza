CREATE TABLE app_user (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    email         VARCHAR(254) NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    display_name  VARCHAR(50)  NOT NULL,
    role          VARCHAR(20)  NOT NULL DEFAULT 'MEMBER',
    xp_total      INTEGER      NOT NULL DEFAULT 0,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT app_user_role_chk CHECK (role IN ('MEMBER', 'INFLUENCER', 'ADMIN')),
    CONSTRAINT app_user_xp_total_chk CHECK (xp_total >= 0)
);
-- Case-insensitive uniqueness: Ana@x.ro and ana@x.ro are the same account.
CREATE UNIQUE INDEX app_user_email_uq ON app_user (lower(email));

CREATE TABLE brand (
    id      BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name    VARCHAR(100) NOT NULL,
    country VARCHAR(60),
    CONSTRAINT brand_name_uq UNIQUE (name)
);
CREATE INDEX brand_name_trgm_idx ON brand USING gin (name gin_trgm_ops);

CREATE TABLE perfume (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    brand_id      BIGINT       NOT NULL REFERENCES brand (id),
    name          VARCHAR(200) NOT NULL,
    concentration VARCHAR(30),
    release_year  SMALLINT,
    description   TEXT,
    status        VARCHAR(10)  NOT NULL DEFAULT 'APPROVED',
    rating_score  DOUBLE PRECISION,  -- Bayesian average, NULL until the first review
    rating_count  INTEGER      NOT NULL DEFAULT 0,
    longevity_avg DOUBLE PRECISION,
    season_share  JSONB        NOT NULL DEFAULT '{}'::jsonb  -- e.g. {"WINTER": 0.6, "AUTUMN": 0.4}
);
-- Not unique: the catalog has distinct perfumes sharing brand and name (men/women versions, reissues).
CREATE INDEX perfume_brand_idx ON perfume (brand_id);
CREATE INDEX perfume_name_trgm_idx ON perfume USING gin (name gin_trgm_ops);
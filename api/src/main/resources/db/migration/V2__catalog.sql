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
    season_share  JSONB        NOT NULL DEFAULT '{}'::jsonb,  -- e.g. {"WINTER": 0.6, "AUTUMN": 0.4}
    CONSTRAINT perfume_status_chk CHECK (status IN ('APPROVED', 'PENDING')),
    CONSTRAINT perfume_release_year_chk CHECK (release_year BETWEEN 1700 AND 2100),
    CONSTRAINT perfume_rating_score_chk CHECK (rating_score BETWEEN 1 AND 5),
    CONSTRAINT perfume_rating_count_chk CHECK (rating_count >= 0),
    CONSTRAINT perfume_longevity_avg_chk CHECK (longevity_avg BETWEEN 1 AND 5),
    -- Two perfumes with the same brand and name and no concentration are still duplicates.
    CONSTRAINT perfume_brand_name_concentration_uq UNIQUE NULLS NOT DISTINCT (brand_id, name, concentration)
);
CREATE INDEX perfume_name_trgm_idx ON perfume USING gin (name gin_trgm_ops);

CREATE TABLE fragrance_note (
    id     BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name   VARCHAR(80) NOT NULL,
    family VARCHAR(60),
    CONSTRAINT fragrance_note_name_uq UNIQUE (name)
);

CREATE TABLE perfume_note (
    perfume_id BIGINT     NOT NULL REFERENCES perfume (id) ON DELETE CASCADE,
    note_id    BIGINT     NOT NULL REFERENCES fragrance_note (id),
    layer      VARCHAR(6) NOT NULL,
    CONSTRAINT perfume_note_pk PRIMARY KEY (perfume_id, note_id, layer),
    CONSTRAINT perfume_note_layer_chk CHECK (layer IN ('TOP', 'MIDDLE', 'BASE'))
);
CREATE INDEX perfume_note_note_idx ON perfume_note (note_id);

-- Embeddings from different model versions are never compared, so the same image
-- can have one row per model version.
CREATE TABLE perfume_image (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    perfume_id    BIGINT       NOT NULL REFERENCES perfume (id) ON DELETE CASCADE,
    image_key     VARCHAR(255) NOT NULL,
    embedding     vector(1024) NOT NULL,  -- L2-normalized
    model_version VARCHAR(50)  NOT NULL,
    source        VARCHAR(10)  NOT NULL DEFAULT 'CATALOG',
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT perfume_image_source_chk CHECK (source IN ('CATALOG', 'USER')),
    CONSTRAINT perfume_image_key_model_uq UNIQUE (image_key, model_version)
);
CREATE INDEX perfume_image_perfume_idx ON perfume_image (perfume_id);
CREATE INDEX perfume_image_embedding_hnsw_idx ON perfume_image USING hnsw (embedding vector_cosine_ops);

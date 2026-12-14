-- Profile avatars unlocked by level (gamification): reviews and confirmed scans earn XP, XP gives
-- the level, and each level from 2 to 12 unlocks one more avatar. The web app draws each avatar
-- from its code.
CREATE TABLE avatar (
    code      VARCHAR(30) PRIMARY KEY,
    name      VARCHAR(60) NOT NULL,
    min_level INTEGER     NOT NULL,
    CONSTRAINT avatar_min_level_chk CHECK (min_level >= 1)
);

INSERT INTO avatar (code, name, min_level) VALUES
    ('LAVENDER',    'Lavandă',            1),
    ('CITRUS',      'Citrice',            1),
    ('MINT',        'Mentă',              1),
    ('ROSE',        'Trandafir',          2),
    ('BLOSSOM',     'Floare de cireș',    3),
    ('COFFEE',      'Cafea',              4),
    ('SANDALWOOD',  'Lemn de santal',     5),
    ('OCEAN',       'Briză marină',       6),
    ('NIGHT',       'Parfum de seară',    7),
    ('CRYSTAL',     'Cristal',            8),
    ('BUTTERFLY',   'Fluture',            9),
    ('DIAMOND',     'Diamant',           10),
    ('STAR',        'Stea',              11),
    ('CROWN',       'Maestru parfumier', 12);

-- NULL keeps the initials avatar.
ALTER TABLE app_user ADD COLUMN avatar_code VARCHAR(30) REFERENCES avatar (code);

-- More system quests, so every day and week has several goals (design report 3.5, step 13: quests are
-- data). Only events the app already awards are counted; SCAN_CONFIRM is capped at 5 a day.
INSERT INTO quest (code, title, period, event_type, target, reward_xp) VALUES
    ('DAILY_SCAN_1',         'Prima scanare a zilei',                     'DAILY',  'SCAN_CONFIRM',       1,  5),
    ('DAILY_SCAN_5',         'Scanează 5 parfumuri',                      'DAILY',  'SCAN_CONFIRM',       5, 20),
    ('DAILY_REVIEW_1',       'Scrie o recenzie',                          'DAILY',  'REVIEW_BASE',        1, 10),
    ('DAILY_WARDROBE_2',     'Adaugă 2 parfumuri în garderobă',           'DAILY',  'WARDROBE_ADD',       2, 10),
    ('WEEKLY_SCAN_25',       'Scanează 25 de parfumuri',                  'WEEKLY', 'SCAN_CONFIRM',      25, 60),
    ('WEEKLY_REVIEW_5',      'Scrie 5 recenzii',                          'WEEKLY', 'REVIEW_BASE',        5, 40),
    ('WEEKLY_REVIEW_TEXT_3', 'Scrie 3 recenzii de cel puțin 80 de caractere', 'WEEKLY', 'REVIEW_TEXT',   3, 30),
    ('WEEKLY_SHELF_2',       'Scanează un parfum și scrie-i recenzia, de 2 ori', 'WEEKLY', 'REVIEW_AFTER_SCAN', 2, 25),
    ('WEEKLY_WARDROBE_5',    'Adaugă 5 parfumuri în garderobă',           'WEEKLY', 'WARDROBE_ADD',       5, 25)
ON CONFLICT (code) DO NOTHING;

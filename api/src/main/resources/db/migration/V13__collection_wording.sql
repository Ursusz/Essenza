-- The wardrobe is called "Colecția mea" in the app; the seeded quest titles and badge descriptions follow.
UPDATE quest SET title = 'Adaugă 2 parfumuri în colecție' WHERE code = 'DAILY_WARDROBE_2';
UPDATE quest SET title = 'Adaugă 5 parfumuri în colecție' WHERE code = 'WEEKLY_WARDROBE_5';
UPDATE badge SET description = '5 parfumuri deținute în colecție' WHERE code = 'COLLECTOR';

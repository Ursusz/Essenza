-- The perfume's rating in the source catalog (Fragrantica: the average of its 1–5 votes and their
-- number), loaded by the ingest job. It is shown next to the community score of the Essenza reviews,
-- which stays separate and starts empty, and it ranks the search results before there are reviews.
ALTER TABLE perfume
    ADD COLUMN catalog_rating DOUBLE PRECISION,
    ADD COLUMN catalog_votes  INTEGER;

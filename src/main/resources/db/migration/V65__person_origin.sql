-- The sheet a transferred person came from (null for a person never transferred).
ALTER TABLE person ADD COLUMN origin VARCHAR(255);

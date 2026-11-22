-- The sheet a transferred person came from (null: never transferred); the last transfer sets it.
ALTER TABLE person ADD COLUMN origin_sheet VARCHAR(255);

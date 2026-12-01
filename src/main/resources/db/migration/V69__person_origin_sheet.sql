-- The sheet a person was transferred from (null: never transferred). A later transfer replaces it.
ALTER TABLE person ADD COLUMN origin_sheet VARCHAR(255);

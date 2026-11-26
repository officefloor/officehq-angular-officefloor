-- The sheet a person was last transferred from; null for a person who was never transferred.
ALTER TABLE person ADD COLUMN origin_sheet VARCHAR(255);

-- The sheet a person was transferred from, and the name they had there (null: not transferred here).
ALTER TABLE person ADD COLUMN origin_sheet VARCHAR(200);
ALTER TABLE person ADD COLUMN origin_name VARCHAR(200);

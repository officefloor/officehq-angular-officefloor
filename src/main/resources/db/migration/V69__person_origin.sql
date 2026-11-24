-- A transferred person remembers the sheet they came from (null for anyone else).
ALTER TABLE person ADD COLUMN origin_sheet VARCHAR(255);

-- The sheet a person was transferred from (null for anyone never transferred): the latest transfer's source.
ALTER TABLE person ADD COLUMN origin_sheet_id VARCHAR(255);

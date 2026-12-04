-- The sheet a person was transferred from (null: added here, not transferred).
ALTER TABLE person ADD COLUMN origin VARCHAR(200);

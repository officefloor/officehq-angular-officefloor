-- Claims are listed newest first by list_seq (per sheet): a new claim takes the sheet's next
-- value, and a claim moved to another person takes it again, so it lists first under them.
ALTER TABLE claim ADD COLUMN list_seq BIGINT;
UPDATE claim SET list_seq = id;
ALTER TABLE claim ALTER COLUMN list_seq SET NOT NULL;

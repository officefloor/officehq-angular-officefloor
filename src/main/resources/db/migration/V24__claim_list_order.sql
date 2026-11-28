-- A claim's place in the list: claims are listed newest first by list_order (then id). A new claim
-- takes the sheet's next place; a claim moved to another person takes the next place too, so it is
-- listed as its new person's newest claim whatever its date.
ALTER TABLE claim ADD COLUMN list_order BIGINT;
UPDATE claim SET list_order = id;
ALTER TABLE claim ALTER COLUMN list_order SET NOT NULL;
CREATE INDEX claim_list_order ON claim (sheet_id, list_order);

-- Where a claim is listed: newest first by list_order (descending). A new claim takes the sheet's next
-- list_order; a claim moved to another person takes it again, so it lists as that person's newest claim.
ALTER TABLE claim ADD COLUMN list_order BIGINT;
UPDATE claim SET list_order = id;

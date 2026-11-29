-- The number of the open claim a claim was split off; null for any other claim (the original shows nothing).
ALTER TABLE claim ADD COLUMN split_from VARCHAR(200);

-- An OPEN claim can be split: the new OPEN claim carrying the split-off amount records the number
-- of the claim it was split from. NULL: not split from any claim (the original shows nothing).
ALTER TABLE claim ADD COLUMN split_from VARCHAR(250);

-- A claim split off another: the number of the OPEN claim it was split from (null for any other claim,
-- including the original of a split).
ALTER TABLE claim ADD COLUMN split_from VARCHAR(220);

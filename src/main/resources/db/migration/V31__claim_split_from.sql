-- A claim split off another: the number of the OPEN claim it was split from. Null for any other claim
-- (the claim split from shows nothing).
ALTER TABLE claim ADD COLUMN split_from VARCHAR(250);

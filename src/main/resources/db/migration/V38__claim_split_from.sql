-- For a claim split off another: the number of the claim it was split from. Null for any other claim.
ALTER TABLE claim ADD COLUMN split_from VARCHAR(255);

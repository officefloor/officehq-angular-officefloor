-- The number of the claim a claim was split from (set on the new claim of a split); NULL for any other.
ALTER TABLE claim ADD COLUMN split_from VARCHAR(255);

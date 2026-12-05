-- The number of the claim a claim was split from (NULL: not split from one).
ALTER TABLE claim ADD COLUMN split_from VARCHAR(600);

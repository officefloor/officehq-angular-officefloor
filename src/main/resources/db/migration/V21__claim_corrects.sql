-- A correction: a claim with a negative amount, naming by number a SETTLED claim of the same person
-- that it corrects (checked by the server). The amount may now be negative, so the check that it is
-- 0.00 or more goes: the amount column is rebuilt without it. corrects is null for any other claim.
ALTER TABLE claim ADD COLUMN amount_new DECIMAL(14, 2);
UPDATE claim SET amount_new = amount;
ALTER TABLE claim DROP COLUMN amount;
ALTER TABLE claim ALTER COLUMN amount_new RENAME TO amount;
ALTER TABLE claim ALTER COLUMN amount SET NOT NULL;
ALTER TABLE claim ADD COLUMN corrects BIGINT;

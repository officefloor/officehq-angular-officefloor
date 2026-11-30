-- A correction: a claim with a negative amount that names, by number, a SETTLED claim of the same
-- person it corrects. The amount may now be below zero (only a correction's is), so the column is
-- rebuilt without its old "0.00 or more" check. corrects is the number of the claim corrected; NULL
-- for a claim that is not a correction.
ALTER TABLE claim ADD COLUMN amount_signed DECIMAL(15, 2);
UPDATE claim SET amount_signed = amount;
ALTER TABLE claim DROP COLUMN amount;
ALTER TABLE claim ALTER COLUMN amount_signed RENAME TO amount;
ALTER TABLE claim ALTER COLUMN amount SET NOT NULL;
ALTER TABLE claim ADD COLUMN corrects INT;

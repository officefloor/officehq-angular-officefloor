-- A correction: a claim with a negative amount, naming by number the settled claim of the same person
-- it corrects. The amount may now be below zero, so the column is replaced by one without the
-- "0.00 or more" check (the store's rules decide when a negative amount is allowed).
ALTER TABLE claim ADD COLUMN signed_amount DECIMAL(15, 2);
UPDATE claim SET signed_amount = amount;
ALTER TABLE claim DROP COLUMN amount;
ALTER TABLE claim ALTER COLUMN signed_amount RENAME TO amount;
ALTER TABLE claim ALTER COLUMN amount SET NOT NULL;
-- The number of the settled claim a correction corrects; null for any other claim.
ALTER TABLE claim ADD COLUMN corrects INT;

-- A correction: a claim with a negative amount, naming (by claim number) the SETTLED claim of the
-- same person it corrects. The amount may now be negative, so its "0.00 or more" check is dropped
-- (the column is rebuilt, keeping every amount); corrects is NULL for an ordinary claim.
ALTER TABLE claim ADD COLUMN signed_amount DECIMAL(14, 2);
UPDATE claim SET signed_amount = amount;
ALTER TABLE claim DROP COLUMN amount;
ALTER TABLE claim ALTER COLUMN signed_amount RENAME TO amount;
ALTER TABLE claim ALTER COLUMN amount SET NOT NULL;
ALTER TABLE claim ADD COLUMN corrects BIGINT;

-- A claim with a negative amount is a correction: it names, by number, the SETTLED claim of the same
-- person it corrects (corrects_number, NULL for an ordinary claim). The amount may now be negative, so
-- the column is rebuilt without its "0 or more" check.
ALTER TABLE claim ADD COLUMN amount_signed BIGINT;
UPDATE claim SET amount_signed = amount_cents;
ALTER TABLE claim DROP COLUMN amount_cents;
ALTER TABLE claim ALTER COLUMN amount_signed RENAME TO amount_cents;
ALTER TABLE claim ALTER COLUMN amount_cents SET NOT NULL;
ALTER TABLE claim ADD COLUMN corrects_number BIGINT;

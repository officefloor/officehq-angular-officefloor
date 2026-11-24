-- A claim with a negative amount is a correction: it names, by number, a SETTLED claim of the
-- same person that it corrects. amount_cents loses its "0 or more" check (recreated without it,
-- which drops that column check), and corrects_number holds the number corrected (NULL when the
-- claim is not a correction).
ALTER TABLE claim ADD COLUMN amount_signed BIGINT;
UPDATE claim SET amount_signed = amount_cents;
ALTER TABLE claim DROP COLUMN amount_cents;
ALTER TABLE claim ALTER COLUMN amount_signed RENAME TO amount_cents;
ALTER TABLE claim ALTER COLUMN amount_cents SET NOT NULL;
ALTER TABLE claim ADD COLUMN corrects_number BIGINT;

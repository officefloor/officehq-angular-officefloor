-- A correction is a claim with a negative amount. It names, by number, the settled claim of the same
-- person it corrects (corrects); NULL for any other claim.
ALTER TABLE claim ADD COLUMN corrects BIGINT;

-- Amounts may now be negative (a correction): replace the column so its "0.00 or more" check goes with it.
ALTER TABLE claim ADD COLUMN amount_signed DECIMAL(14,2);
UPDATE claim SET amount_signed = amount;
ALTER TABLE claim DROP COLUMN amount;
ALTER TABLE claim ALTER COLUMN amount_signed RENAME TO amount;
ALTER TABLE claim ALTER COLUMN amount SET NOT NULL;

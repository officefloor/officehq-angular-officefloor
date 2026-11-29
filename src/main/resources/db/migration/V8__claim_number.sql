-- A claim's number: given when the claim is opened, the next on its sheet (1, 2, ...), with no gaps
-- and never reused. A draft has none; voiding a claim clears it (the number is not given again).
-- The sheet keeps the last number given; opening a claim increments it under the sheet row's lock,
-- so two claims opened at the same moment get different numbers.
ALTER TABLE sheet ADD COLUMN last_claim_number INT DEFAULT 0 NOT NULL;
ALTER TABLE claim ADD COLUMN claim_number INT;

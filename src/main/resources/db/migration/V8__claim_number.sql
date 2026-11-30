-- A claim's number: given when the claim is opened, the sheet's next number (1, 2, ...), with no
-- gaps and never reused. A draft has none; voiding a claim clears it (the number is not given out
-- again). The sheet keeps the last number it gave out.
ALTER TABLE sheet ADD COLUMN last_claim_number INT NOT NULL DEFAULT 0;
ALTER TABLE claim ADD COLUMN claim_number INT;

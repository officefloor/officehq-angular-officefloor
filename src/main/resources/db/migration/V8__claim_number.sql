-- Claim numbers: an opened claim takes the sheet's next number (1, 2, ...), never reused. A draft has
-- no number; voiding a claim clears its number (the number is not given out again).
ALTER TABLE sheet ADD COLUMN last_number BIGINT NOT NULL DEFAULT 0;
ALTER TABLE claim ADD COLUMN number BIGINT;

-- A claim's number: given when it is opened, the sheet's next number (1, 2, ...), no gaps and never
-- reused. A draft has none; voiding a claim clears it (the number is not handed out again).
-- sheet.last_claim_number is the last number handed out on the sheet.
ALTER TABLE sheet ADD COLUMN last_claim_number BIGINT DEFAULT 0 NOT NULL;
ALTER TABLE claim ADD COLUMN number BIGINT;
CREATE UNIQUE INDEX claim_sheet_number ON claim (sheet_id, number);

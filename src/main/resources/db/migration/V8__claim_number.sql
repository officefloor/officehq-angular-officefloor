-- A claim's number: given when it is opened (1, 2, ... per sheet, no gaps, never reused);
-- NULL while a draft and once voided. The sheet keeps the last number it gave out.
ALTER TABLE sheet ADD COLUMN last_claim_number BIGINT DEFAULT 0 NOT NULL;
ALTER TABLE claim ADD COLUMN claim_number BIGINT;

-- A claim's number: given when it is opened, the sheet's next one (1, 2, ...), never reused.
-- A draft has none; voiding clears it (the number stays used). claim_seq is the last number given.
ALTER TABLE sheet ADD COLUMN claim_seq BIGINT DEFAULT 0 NOT NULL;
ALTER TABLE claim ADD COLUMN number BIGINT;
ALTER TABLE claim ADD CONSTRAINT claim_number_unique UNIQUE (sheet_id, number);

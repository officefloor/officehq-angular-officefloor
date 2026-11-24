-- A claim's number: given when the claim is opened, the next on its sheet (1, 2, ...), with no
-- gaps and never reused. A draft has none; voiding a claim clears it (the number stays used).
ALTER TABLE sheet ADD COLUMN claims_numbered BIGINT DEFAULT 0 NOT NULL;
ALTER TABLE claim ADD COLUMN number BIGINT;

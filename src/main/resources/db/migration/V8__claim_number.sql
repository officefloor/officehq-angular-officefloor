-- A claim's number: given when it is opened, the sheet's next number (1, 2, ... with no gaps, never
-- reused). A DRAFT has none; voiding clears it. sheet.last_claim_number is the last number given.
ALTER TABLE claim ADD COLUMN number INT;
ALTER TABLE sheet ADD COLUMN last_claim_number INT NOT NULL DEFAULT 0;
-- Claims already OPEN or SETTLED are numbered in the order they were added.
MERGE INTO claim c USING (
    SELECT id, ROW_NUMBER() OVER (PARTITION BY sheet_id ORDER BY id) AS n
    FROM claim WHERE status IN ('OPEN', 'SETTLED')) s
ON c.id = s.id
WHEN MATCHED THEN UPDATE SET c.number = s.n;
UPDATE sheet SET last_claim_number = COALESCE((SELECT MAX(number) FROM claim WHERE claim.sheet_id = sheet.id), 0);

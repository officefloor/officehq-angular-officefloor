-- A bulk settle that settles at least one claim (PENDING counts) is a batch, numbered 1, 2, ... per sheet.
-- The sheet keeps the number of its last batch (0: none); a claim keeps the batch that settled it (null: none).
ALTER TABLE sheet ADD COLUMN last_settle_batch INT DEFAULT 0 NOT NULL;
ALTER TABLE claim ADD COLUMN settle_batch INT;

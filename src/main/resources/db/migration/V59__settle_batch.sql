-- A bulk settle that settles at least one claim (one sent to PENDING counts) is a batch, numbered 1, 2, ... per
-- sheet in order. The sheet keeps the number of its last batch (0 = none); a claim settled by a batch keeps its
-- batch number (NULL = not settled by a batch).
ALTER TABLE sheet ADD COLUMN settle_batch INT DEFAULT 0 NOT NULL;
ALTER TABLE ASOF.sheet ADD COLUMN settle_batch INT DEFAULT 0 NOT NULL;
ALTER TABLE claim ADD COLUMN settle_batch INT;
ALTER TABLE ASOF.claim ADD COLUMN settle_batch INT;

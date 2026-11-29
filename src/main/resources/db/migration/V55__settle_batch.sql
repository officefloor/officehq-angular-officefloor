-- A bulk settle that settles at least one claim (one left PENDING counts) is a batch, numbered 1, 2, ...
-- per sheet in the order they happen. The sheet keeps the number of its last batch (0 for none); each
-- claim settled by a batch keeps that batch's number (null for a claim settled one at a time, or never).
ALTER TABLE sheet ADD COLUMN last_settle_batch INT NOT NULL DEFAULT 0;
ALTER TABLE claim ADD COLUMN settle_batch INT;

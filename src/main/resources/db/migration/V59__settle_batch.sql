-- Settle batches: a bulk settle that settles at least one claim (one going PENDING counts) is a batch,
-- numbered 1, 2, ... per sheet in the order they happen. The sheet counts its batches; each claim
-- settled by a batch keeps its number. NULL for a claim settled one at a time, or never settled.
ALTER TABLE sheet ADD COLUMN settle_batches INT NOT NULL DEFAULT 0;
ALTER TABLE claim ADD COLUMN settle_batch INT;

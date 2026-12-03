-- Settle batches: a bulk settle that settles at least one claim (one going to PENDING counts) is a batch,
-- numbered 1, 2, ... per sheet. last_batch is the sheet's last batch number (0: none yet); a claim's
-- settle_batch is the batch that settled it (null when settled one at a time, or never settled).
ALTER TABLE sheet ADD COLUMN last_batch INT DEFAULT 0 NOT NULL;
ALTER TABLE claim ADD COLUMN settle_batch INT;

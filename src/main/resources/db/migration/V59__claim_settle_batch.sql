-- The bulk settle batch that settled a claim (numbered 1, 2, ... on the sheet in the order the batches happen; null for
-- a claim settled one at a time or never settled), and the key the screen gave that bulk settle, so every claim it
-- settles joins the same batch.
ALTER TABLE claim ADD COLUMN settle_batch INT;
ALTER TABLE claim ADD COLUMN batch_key VARCHAR(64);

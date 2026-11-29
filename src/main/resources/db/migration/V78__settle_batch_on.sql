-- The sheet's today on which the bulk-settle batch that settled a claim was made (null while no batch
-- settled it), so the as-of view shows only the batches made on or before its date. A claim settled by
-- a batch before this was kept counts as settled at the beginning of time (0001-01-01).
ALTER TABLE claim ADD COLUMN settle_batch_on DATE;
UPDATE claim SET settle_batch_on = DATE '0001-01-01' WHERE settle_batch IS NOT NULL;

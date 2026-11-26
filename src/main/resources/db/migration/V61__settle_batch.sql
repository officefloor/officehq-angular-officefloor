-- A bulk settle that settles at least one claim (PENDING counts) is a batch, numbered 1, 2, ... per sheet.
-- claim.batch: the batch that settled the claim, NULL when settled one at a time or never settled.
-- sheet.last_batch: the number of the sheet's last batch, NULL when there has been none.
ALTER TABLE claim ADD COLUMN batch INTEGER;
ALTER TABLE sheet ADD COLUMN last_batch INTEGER;

-- A bulk settle that settles at least one claim is a batch, numbered 1, 2, ... on its sheet.
-- claim.batch is the batch that settled the claim (null when settled one at a time or not settled);
-- sheet.last_batch is the number of the sheet's last batch (null when there has been none).
ALTER TABLE claim ADD COLUMN batch INT;
ALTER TABLE sheet ADD COLUMN last_batch INT;

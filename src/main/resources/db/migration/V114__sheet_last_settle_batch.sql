-- The number of the sheet's last bulk-settle batch (null when none): kept on the sheet, so it stands even once the
-- claims it settled have left the sheet (a transfer drops their batch).
ALTER TABLE sheet ADD COLUMN last_settle_batch INT;

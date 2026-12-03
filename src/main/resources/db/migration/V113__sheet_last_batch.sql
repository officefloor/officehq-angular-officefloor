-- The number of the sheet's last bulk settle batch (null: none yet): kept on the sheet, so it stays when the
-- claims of that batch leave the sheet (a person transferred), and batch numbers are never reused.
ALTER TABLE sheet ADD COLUMN last_batch INT;
UPDATE sheet s SET last_batch = (SELECT MAX(c.settle_batch) FROM claim c WHERE c.sheet_id = s.id);

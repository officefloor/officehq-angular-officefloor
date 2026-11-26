-- The sheet-today of the sheet a person last arrived on by transfer, on the day they arrived; null when never transferred.
ALTER TABLE person ADD COLUMN transferred_on DATE;

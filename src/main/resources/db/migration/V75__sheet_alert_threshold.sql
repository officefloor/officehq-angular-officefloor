-- The sheet's alert threshold (two decimals; null: off). Not dated. A change that takes a person's
-- due-total from at or below it (or none) to above it writes an ALERT line.
ALTER TABLE sheet ADD COLUMN alert_threshold NUMERIC(14, 2);

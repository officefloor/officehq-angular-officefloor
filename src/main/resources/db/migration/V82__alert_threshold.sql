-- The sheet's alert threshold: two decimals, NULL when off. Not dated. A person whose due-total crosses above it
-- writes an ALERT audit line.
ALTER TABLE sheet ADD COLUMN alert_threshold DECIMAL(19, 2);

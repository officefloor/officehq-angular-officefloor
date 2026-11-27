-- The alert threshold (two decimals, 0.00 or more; NULL = off; not dated): a person whose due-total crosses above it
-- is audited with an ALERT line.
ALTER TABLE sheet ADD COLUMN alert_threshold DECIMAL(14, 2);
ALTER TABLE ASOF.sheet ADD COLUMN alert_threshold DECIMAL(14, 2);

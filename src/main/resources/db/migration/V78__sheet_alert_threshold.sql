-- The alert threshold: a person whose due-total rises above it is alerted (an ALERT audit line).
-- Not dated; NULL (blank) is off.
ALTER TABLE sheet ADD COLUMN alert_threshold DECIMAL(15, 2);

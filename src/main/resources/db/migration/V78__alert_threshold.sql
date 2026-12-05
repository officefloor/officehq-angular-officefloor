-- The sheet's alert threshold in cents (NULL: off, not dated): a person whose due-total crosses above it is alerted.
ALTER TABLE sheet ADD COLUMN alert_threshold_cents BIGINT;

-- The sheet's alert threshold in cents (NULL: off; not dated): a person whose due-total crosses from
-- at or below it (or no due-total) to above it is recorded with an ALERT line.
ALTER TABLE sheet ADD COLUMN alert_threshold BIGINT;

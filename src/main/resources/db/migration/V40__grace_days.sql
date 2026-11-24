-- Grace days (NULL: off): when the sheet's today is changed, every open period whose to-date plus
-- the grace days is before the new today is closed automatically.
ALTER TABLE sheet ADD COLUMN grace_days INT;

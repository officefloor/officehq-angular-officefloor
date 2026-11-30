-- Grace days: while set, changing the sheet's today closes every open period whose to-date plus the
-- grace days is before the new today. Not dated; NULL (blank) is off.
ALTER TABLE sheet ADD COLUMN grace_days INT;

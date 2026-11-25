-- The sheet's grace days: a whole number of days, NULL when off. Not dated. When the sheet's today changes, every
-- open period whose to-date plus the grace days is before the new today is closed.
ALTER TABLE sheet ADD COLUMN grace_days INTEGER;

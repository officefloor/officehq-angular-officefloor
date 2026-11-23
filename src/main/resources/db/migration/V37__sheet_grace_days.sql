-- Grace days: when the sheet's today changes, every open period whose to-date plus this many days is
-- before the new today is closed automatically (null: off). Not dated.
ALTER TABLE sheet ADD COLUMN grace_days INT;

-- Grace days (NULL: off, not dated): when the sheet's today changes, each open period whose to-date plus
-- them is before the new today is closed, as a close by hand would.
ALTER TABLE sheet ADD COLUMN grace_days INT;

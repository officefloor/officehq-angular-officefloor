-- The sheet a sheet was cloned from (its id; NULL = not a clone): a grade with no rate in force on a date on the
-- sheet nor up its parents takes the source sheet's rate (then up that sheet's parents and source).
ALTER TABLE sheet ADD COLUMN cloned_from VARCHAR(200);
ALTER TABLE ASOF.sheet ADD COLUMN cloned_from VARCHAR(200);

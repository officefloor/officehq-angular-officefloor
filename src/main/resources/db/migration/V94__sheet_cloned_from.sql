-- The sheet a sheet was cloned from (null for a sheet that was not cloned): a grade with no rate in
-- force on the clone nor on its parents falls back on that sheet's rates.
ALTER TABLE sheet ADD COLUMN cloned_from VARCHAR(200);

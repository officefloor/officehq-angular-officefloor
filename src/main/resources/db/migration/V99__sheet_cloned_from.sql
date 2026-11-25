-- The sheet a sheet was cloned from: a grade with no rate in force on the sheet nor its parents
-- goes by the rate of the sheet it was cloned from (and so on up that sheet's parents and source).
ALTER TABLE sheet ADD COLUMN cloned_from VARCHAR(200);

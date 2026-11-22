-- The sheet a sheet was cloned from (null: not a clone). A grade with no rate in force on the sheet nor its parents
-- takes the rate of this sheet (and so on up its parents and source).
ALTER TABLE sheet ADD COLUMN cloned_from VARCHAR(200);

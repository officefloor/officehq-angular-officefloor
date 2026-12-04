-- The sheet this sheet was cloned from (null: not a clone). Where a grade has no rate in force on the sheet
-- nor on its parents, the rate of this sheet (and its parents and source, and so on) applies.
ALTER TABLE sheet ADD COLUMN cloned_from VARCHAR(200);

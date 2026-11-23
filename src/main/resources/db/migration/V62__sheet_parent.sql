-- The sheet's parent sheet (null: none). Not dated. A grade with no rate in force on a date here takes
-- the parent's rate for that date, then the parent's parent's, up to three levels up.
ALTER TABLE sheet ADD COLUMN parent VARCHAR(255);

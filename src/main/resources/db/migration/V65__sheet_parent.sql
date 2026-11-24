-- The sheet's parent sheet (NULL: none; not dated): a grade with no rate in force on a date on this
-- sheet takes its parent's rate for that date, then the parent's parent, up to three levels up.
ALTER TABLE sheet ADD COLUMN parent_id VARCHAR(200);

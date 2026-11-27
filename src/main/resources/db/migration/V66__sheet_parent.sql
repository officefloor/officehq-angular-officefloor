-- The parent sheet (its id; NULL = none; not dated): a grade with no rate in force on a date on this sheet takes
-- the parent's rate for that grade and date, then the parent's parent, up to three levels up.
ALTER TABLE sheet ADD COLUMN parent VARCHAR(200);
ALTER TABLE ASOF.sheet ADD COLUMN parent VARCHAR(200);

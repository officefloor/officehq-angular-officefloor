-- A sheet's default grade (A, B or C; NULL: A; not dated): the grade the quick-add bar gives a new
-- person, and the grade an imported line with a blank grade takes.
ALTER TABLE sheet ADD COLUMN default_grade VARCHAR(1) CHECK (default_grade IS NULL OR default_grade IN ('A', 'B', 'C'));

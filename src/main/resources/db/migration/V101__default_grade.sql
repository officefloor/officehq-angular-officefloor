-- The sheet's default grade (A, B or C; NULL = A; not dated): the grade the quick-add bar gives a new person and an
-- import line with a blank grade takes. Changing it changes no one already on the sheet.
ALTER TABLE sheet ADD COLUMN default_grade VARCHAR(1);
ALTER TABLE ASOF.sheet ADD COLUMN default_grade VARCHAR(1);

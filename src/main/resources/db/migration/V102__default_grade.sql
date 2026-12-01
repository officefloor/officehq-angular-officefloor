-- The sheet's default grade (A, B or C; null: blank, A): the grade a quick-added person takes, and the grade of
-- an import line whose grade is blank. Not dated; changing it changes no one.
ALTER TABLE sheet ADD COLUMN default_grade VARCHAR(1);

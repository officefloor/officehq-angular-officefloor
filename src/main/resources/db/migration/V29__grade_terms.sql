-- Terms per grade: a grade with a row here uses its own terms in days; a grade without one uses
-- the sheet's terms (sheet.terms_days).
CREATE TABLE grade_terms (
  sheet_id   VARCHAR(200) NOT NULL REFERENCES sheet (id),
  grade      VARCHAR(1)   NOT NULL,
  terms_days INT          NOT NULL CHECK (terms_days >= 0),
  PRIMARY KEY (sheet_id, grade)
);

-- A claim's due-by is fixed when it is created: its date plus the terms of its person's grade in
-- force on that date. It does not move when the terms or the claim's date change later.
ALTER TABLE claim ADD COLUMN due_by DATE;
UPDATE claim c SET due_by = DATEADD(DAY, (SELECT s.terms_days FROM sheet s WHERE s.id = c.sheet_id), c.claim_date);
ALTER TABLE claim ALTER COLUMN due_by SET NOT NULL;

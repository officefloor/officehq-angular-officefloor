-- Terms per grade: a grade with its own terms (in days) uses them; a grade without uses the sheet's terms.
CREATE TABLE sheet_grade_terms (
    sheet_id   VARCHAR(200) NOT NULL REFERENCES sheet (id),
    grade      VARCHAR(1)   NOT NULL,
    terms_days INT          NOT NULL CHECK (terms_days >= 0),
    PRIMARY KEY (sheet_id, grade)
);
-- A claim's due-by is fixed when it is created: its date plus the terms of its person's grade in force on
-- its date. It does not change when the terms or the claim's date change later.
ALTER TABLE claim ADD COLUMN due_by DATE;
UPDATE claim SET due_by = DATEADD('DAY', (SELECT s.terms_days FROM sheet s WHERE s.id = claim.sheet_id), claim_date);
ALTER TABLE claim ALTER COLUMN due_by SET NOT NULL;

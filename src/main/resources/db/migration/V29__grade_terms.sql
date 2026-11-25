-- Terms per grade: a grade with a row here uses its own terms; a grade without one uses the sheet's terms.
CREATE TABLE sheet_grade_terms (
    sheet_id VARCHAR(200) NOT NULL REFERENCES sheet (id),
    grade VARCHAR(1) NOT NULL,
    terms INT NOT NULL,
    CONSTRAINT sheet_grade_terms_key PRIMARY KEY (sheet_id, grade)
);
-- A claim's due-by is fixed when the claim is created (its date plus the terms of its person's grade in force on
-- its date); existing claims keep the due-by they show now (their date plus the sheet's terms).
ALTER TABLE claim ADD COLUMN due_by DATE;
UPDATE claim c SET due_by = DATEADD(DAY, (SELECT s.terms FROM sheet s WHERE s.id = c.sheet_id), c.claim_date);

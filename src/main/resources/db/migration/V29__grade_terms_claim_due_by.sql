-- Terms per grade: a grade with its own terms uses them; a grade without uses the sheet's terms.
CREATE TABLE grade_terms (
    sheet_id   VARCHAR(200) NOT NULL REFERENCES sheet (id),
    grade      VARCHAR(1)   NOT NULL,
    terms_days INT          NOT NULL,
    PRIMARY KEY (sheet_id, grade)
);
-- A claim's due-by is fixed when the claim is created (its date plus the terms of its person's grade in
-- force on its date); it does not move when the terms or the claim's date change later. Existing claims
-- take the due-by they show now: their date plus the sheet's terms.
ALTER TABLE claim ADD COLUMN due_by DATE;
UPDATE claim c SET due_by = DATEADD(DAY, (SELECT s.terms_days FROM sheet s WHERE s.id = c.sheet_id), c.claim_date);

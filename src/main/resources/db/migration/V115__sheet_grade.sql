-- The grades added to a sheet beyond the built-in A, B and C: a code of one to three capital letters, added at
-- most once. Every column holding a grade widens to three characters.
CREATE TABLE sheet_grade (
    sheet_id VARCHAR(200) NOT NULL REFERENCES sheet (id),
    grade    VARCHAR(3)   NOT NULL,
    PRIMARY KEY (sheet_id, grade)
);
CREATE TABLE ASOF.sheet_grade (
    sheet_id VARCHAR(400) NOT NULL,
    grade    VARCHAR(3)   NOT NULL
);
CREATE INDEX "ASOF_SHEET_GRADE_SHEET" ON ASOF.sheet_grade (sheet_id);
ALTER TABLE person ALTER COLUMN grade VARCHAR(3);
ALTER TABLE ASOF.person ALTER COLUMN grade VARCHAR(3);
ALTER TABLE person_grade ALTER COLUMN grade VARCHAR(3);
ALTER TABLE ASOF.person_grade ALTER COLUMN grade VARCHAR(3);
ALTER TABLE grade_rate ALTER COLUMN grade VARCHAR(3);
ALTER TABLE ASOF.grade_rate ALTER COLUMN grade VARCHAR(3);
ALTER TABLE grade_terms ALTER COLUMN grade VARCHAR(3);
ALTER TABLE ASOF.grade_terms ALTER COLUMN grade VARCHAR(3);
ALTER TABLE sheet_grade_retired ALTER COLUMN grade VARCHAR(3);
ALTER TABLE ASOF.sheet_grade_retired ALTER COLUMN grade VARCHAR(3);
ALTER TABLE sheet ALTER COLUMN default_grade VARCHAR(3);
ALTER TABLE ASOF.sheet ALTER COLUMN default_grade VARCHAR(3);

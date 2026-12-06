-- The grades added on a sheet, beyond A, B and C which every sheet has: a code of one to three capital letters.
CREATE TABLE sheet_grade (
    sheet_id VARCHAR(200) NOT NULL REFERENCES sheet (id),
    grade    VARCHAR(3)   NOT NULL,
    PRIMARY KEY (sheet_id, grade)
);
-- A grade code may now be up to three letters wherever a grade is kept.
ALTER TABLE person ALTER COLUMN grade SET DATA TYPE VARCHAR(3);
ALTER TABLE person_grade ALTER COLUMN grade SET DATA TYPE VARCHAR(3);
ALTER TABLE rate ALTER COLUMN grade SET DATA TYPE VARCHAR(3);
ALTER TABLE rate_version ALTER COLUMN grade SET DATA TYPE VARCHAR(3);
ALTER TABLE sheet_grade_terms ALTER COLUMN grade SET DATA TYPE VARCHAR(3);
ALTER TABLE sheet ALTER COLUMN default_grade SET DATA TYPE VARCHAR(3);

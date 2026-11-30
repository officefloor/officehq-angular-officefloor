-- A person's grade is dated: each row records a grade from a date. The first grade a person was given
-- has a NULL from-date and applies from the beginning of time; a claim uses the grade in force on its
-- date (the one whose from-date is the latest on or before it), and the list shows the one in force on
-- the sheet's today. A person has at most one grade per from-date. person.grade is no longer read.
CREATE TABLE person_grade (
    sheet_id VARCHAR(200) NOT NULL REFERENCES sheet (id),
    person_id BIGINT NOT NULL REFERENCES person (id),
    grade VARCHAR(1) NOT NULL,
    from_date DATE,
    CONSTRAINT person_grade_from UNIQUE NULLS NOT DISTINCT (person_id, from_date)
);
CREATE INDEX person_grade_sheet ON person_grade (sheet_id, person_id);
INSERT INTO person_grade (sheet_id, person_id, grade, from_date) SELECT sheet_id, id, grade, NULL FROM person;

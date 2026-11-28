-- A person's grade is dated. person.grade is the first grade the person was given: it applies from
-- the beginning of time. Each later grade is recorded here from a date; the grade in force on a date
-- is the one whose from-date is the latest on or before it, else person.grade. Recording a grade
-- for a from-date the person already has replaces it (at most one row per person and from-date).
CREATE TABLE person_grade (
    id        BIGINT AUTO_INCREMENT PRIMARY KEY,
    sheet_id  VARCHAR(200) NOT NULL REFERENCES sheet (id) ON DELETE CASCADE,
    person_id BIGINT       NOT NULL REFERENCES person (id) ON DELETE CASCADE,
    from_date DATE         NOT NULL,
    grade     VARCHAR(1)   NOT NULL,
    CONSTRAINT person_grade_once UNIQUE (person_id, from_date)
);
CREATE INDEX person_grade_sheet ON person_grade (sheet_id, person_id, from_date);

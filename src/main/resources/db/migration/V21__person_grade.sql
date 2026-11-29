-- A person's grade is dated: each row is a grade the person holds from its from-date on. The grade a
-- person was first given has no from-date (null): it applies from the beginning of time. The grade in
-- force on a date is the one whose from-date is the latest on or before it. Recording a grade from a
-- from-date the person already has replaces it. person.grade keeps the grade first given.
CREATE TABLE person_grade (
    sheet_id   VARCHAR(200) NOT NULL REFERENCES sheet (id),
    person_id  BIGINT       NOT NULL REFERENCES person (id),
    grade      CHAR(1)      NOT NULL CHECK (grade IN ('A', 'B', 'C')),
    from_date  DATE,
    set_by     VARCHAR(200) NOT NULL,
    set_at     TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX person_grade_person ON person_grade (person_id, from_date);
CREATE INDEX person_grade_sheet ON person_grade (sheet_id);
INSERT INTO person_grade (sheet_id, person_id, grade, from_date, set_by)
    SELECT sheet_id, id, grade, NULL, created_by FROM person;

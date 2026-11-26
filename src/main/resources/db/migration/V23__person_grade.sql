-- A person's grades by from-date: the grade in force on a date is the one with the latest from-date on or
-- before it. The first grade a person was given has no from-date (NULL): it applies from the beginning of
-- time. person.grade keeps that first grade; the grades in force are read from here.
CREATE TABLE person_grade (
    sheet_id  VARCHAR(200) NOT NULL REFERENCES sheet (id),
    person_id BIGINT       NOT NULL REFERENCES person (id),
    grade     VARCHAR(1)   NOT NULL,
    from_date DATE
);
CREATE INDEX person_grade_sheet ON person_grade (sheet_id, person_id, from_date);
INSERT INTO person_grade (sheet_id, person_id, grade, from_date) SELECT sheet_id, id, grade, NULL FROM person;

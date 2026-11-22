-- A person's grades, each from a date: the one with the latest from-date on or before a day is in
-- force that day. The first grade a person was given has no from-date: it applies from the
-- beginning of time. Saving a grade from a date already recorded replaces that one.
CREATE TABLE person_grade (
  person_id BIGINT     NOT NULL REFERENCES person(id) ON DELETE CASCADE,
  from_date DATE,
  grade     VARCHAR(1) NOT NULL CHECK (grade IN ('A', 'B', 'C'))
);
CREATE INDEX person_grade_person ON person_grade(person_id, from_date);
INSERT INTO person_grade (person_id, from_date, grade) SELECT id, NULL, grade FROM person;

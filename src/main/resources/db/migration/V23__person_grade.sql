-- A person's grade is dated: each save records a grade from a date, keeping the ones already
-- recorded (one per from-date; recording again on the same from-date replaces it). The first grade
-- a person was given has a NULL from-date and applies from the beginning of time. A claim uses the
-- grade in force on its date; the list shows the grade in force on the sheet's today.
-- person.grade keeps the grade the person was first given and is no longer read.
CREATE TABLE person_grade (
  sheet_id   VARCHAR(200) NOT NULL REFERENCES sheet (id),
  person_id  BIGINT       NOT NULL REFERENCES person (id),
  grade      VARCHAR(1)   NOT NULL,
  from_date  DATE,
  set_by     VARCHAR(200) NOT NULL,
  set_at     TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT person_grade_from UNIQUE NULLS NOT DISTINCT (person_id, from_date)
);
CREATE INDEX person_grade_sheet ON person_grade (sheet_id, person_id);
INSERT INTO person_grade (sheet_id, person_id, grade, from_date, set_by)
  SELECT sheet_id, id, grade, NULL, created_by FROM person;

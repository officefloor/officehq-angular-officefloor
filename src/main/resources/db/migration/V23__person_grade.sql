-- A person's grades, each in force from its from-date (null: from the beginning of time) until the
-- person's next grade takes over. The first grade a person was given has no from-date. person.grade
-- keeps the grade last recorded and is no longer read.
CREATE TABLE person_grade (
    person_id BIGINT NOT NULL REFERENCES person(id),
    from_date DATE,
    grade VARCHAR(1) NOT NULL
);
CREATE INDEX person_grade_person ON person_grade(person_id);
INSERT INTO person_grade (person_id, from_date, grade) SELECT id, NULL, grade FROM person;

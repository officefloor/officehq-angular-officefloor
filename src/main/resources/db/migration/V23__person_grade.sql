-- A person's grade is dated: each grade is in force from its from-date (NULL: from the beginning of
-- time, the first grade the person was given) until the next one. One grade per person and from-date.
-- person.grade keeps the first grade given; the grades in force come from this table.
CREATE TABLE person_grade (
    person_id BIGINT     NOT NULL REFERENCES person (id),
    from_date DATE,
    grade     VARCHAR(1) NOT NULL,
    CONSTRAINT person_grade_from UNIQUE NULLS NOT DISTINCT (person_id, from_date)
);
INSERT INTO person_grade (person_id, from_date, grade) SELECT id, NULL, grade FROM person;

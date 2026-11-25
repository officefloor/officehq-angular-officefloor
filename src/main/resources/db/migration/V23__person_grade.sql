-- A person's grade is dated: person.grade is the first grade they were given, which applies from the beginning of
-- time; each later grade recorded applies from its from-date on, until a later from-date of the same person.
CREATE TABLE person_grade (
    sheet_id VARCHAR(200) NOT NULL REFERENCES sheet (id),
    person_id BIGINT NOT NULL REFERENCES person (id),
    from_date DATE NOT NULL,
    grade CHAR(1) NOT NULL CHECK (grade IN ('A', 'B', 'C')),
    PRIMARY KEY (person_id, from_date)
);
CREATE INDEX person_grade_sheet ON person_grade (sheet_id);

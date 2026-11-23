-- A person's own terms can be dated: each row is in force from its from-date until the next takes
-- over; before the earliest, person.terms (the terms from the beginning of time) applies. A row with
-- no terms means none of the person's own (the grade's or the sheet's terms).
CREATE TABLE person_terms (
    person_id BIGINT NOT NULL REFERENCES person(id),
    from_date DATE NOT NULL,
    terms INTEGER
);
CREATE INDEX person_terms_person ON person_terms(person_id);

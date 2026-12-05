-- A person's own terms can be dated: each row is in force from its from-date until the next one
-- (days NULL: none of their own from then, the terms of their grade or the sheet apply). One row per
-- person and from-date. person.terms keeps the terms from the beginning of time, before any of these.
CREATE TABLE person_terms (
    person_id BIGINT NOT NULL REFERENCES person (id),
    from_date DATE   NOT NULL,
    days      INT    NULL,
    CONSTRAINT person_terms_from UNIQUE (person_id, from_date)
);

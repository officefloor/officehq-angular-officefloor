-- A person's own terms are dated: each row records the person's terms (days; NULL: none, so the grade's or the
-- sheet's terms apply) from a date. person.terms keeps the terms from the beginning of time. A claim uses the
-- terms in force on its date (the row whose from-date is the latest on or before it, else person.terms); the list
-- shows those in force on the sheet's today. A person has at most one row per from-date.
CREATE TABLE person_terms (
    sheet_id VARCHAR(200) NOT NULL REFERENCES sheet (id),
    person_id BIGINT NOT NULL REFERENCES person (id),
    from_date DATE NOT NULL,
    terms INTEGER,
    CONSTRAINT person_terms_from UNIQUE (person_id, from_date)
);
CREATE INDEX person_terms_sheet ON person_terms (sheet_id, person_id);

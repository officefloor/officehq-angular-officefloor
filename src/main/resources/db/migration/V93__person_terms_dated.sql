-- A person's own terms are dated: person.terms are the terms recorded from the beginning of time (null: none); each
-- dated terms recorded here applies from its from-date on, until a later from-date of the same person. A NULL terms
-- records "none" from that date (a claim is then due by the grade's terms, else the sheet's).
CREATE TABLE person_terms (
    sheet_id VARCHAR(200) NOT NULL REFERENCES sheet (id),
    person_id BIGINT NOT NULL REFERENCES person (id),
    from_date DATE NOT NULL,
    terms INT,
    PRIMARY KEY (person_id, from_date)
);
CREATE INDEX person_terms_sheet ON person_terms (sheet_id);

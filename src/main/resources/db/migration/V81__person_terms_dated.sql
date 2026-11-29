-- A person's own terms may be dated: each row is the terms (in days; null for none) the person has from
-- its from-date on. person.terms keeps the terms from the beginning of time (null for none). The terms in
-- force on a date are those of the row whose from-date is the latest on or before it, else person.terms;
-- none in force means the grade's or the sheet's terms. Recording terms from a from-date the person
-- already has replaces them. made_on is the sheet's today when last recorded.
CREATE TABLE person_terms (
    sheet_id   VARCHAR(200) NOT NULL REFERENCES sheet (id),
    person_id  BIGINT       NOT NULL REFERENCES person (id),
    terms      INT,
    from_date  DATE         NOT NULL,
    set_by     VARCHAR(200) NOT NULL,
    made_on    DATE,
    PRIMARY KEY (sheet_id, person_id, from_date)
);
CREATE INDEX person_terms_person ON person_terms (person_id, from_date);

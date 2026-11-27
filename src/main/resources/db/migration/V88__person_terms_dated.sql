-- A person's own terms by from-date: the terms in force on a date are those with the latest from-date on or before
-- it; with none on or before it, the person's terms from the beginning of time (person.terms_days). terms_days NULL
-- here records "no own terms" from that date (the grade's or the sheet's terms then apply).
CREATE TABLE person_terms (
    sheet_id   VARCHAR(200) NOT NULL REFERENCES sheet (id),
    person_id  BIGINT       NOT NULL REFERENCES person (id),
    from_date  DATE         NOT NULL,
    terms_days INT,
    PRIMARY KEY (sheet_id, person_id, from_date)
);
CREATE TABLE ASOF.person_terms (
    sheet_id   VARCHAR(400) NOT NULL,
    person_id  BIGINT       NOT NULL,
    from_date  DATE         NOT NULL,
    terms_days INT
);
CREATE INDEX "ASOF_PERSON_TERMS_SHEET" ON ASOF.person_terms (sheet_id);

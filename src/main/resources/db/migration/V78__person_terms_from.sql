-- A person's own terms are dated. person.terms are the terms recorded from the beginning of time
-- (null: none). Each later record is kept here from a date (terms null: none from then on); the
-- person's terms in force on a date are those with the latest from-date on or before it, else
-- person.terms. Recording terms for a from-date the person already has replaces it.
CREATE TABLE person_terms (
    id        BIGINT AUTO_INCREMENT PRIMARY KEY,
    sheet_id  VARCHAR(200) NOT NULL REFERENCES sheet (id) ON DELETE CASCADE,
    person_id BIGINT       NOT NULL REFERENCES person (id) ON DELETE CASCADE,
    from_date DATE         NOT NULL,
    terms     INT,
    CONSTRAINT person_terms_once UNIQUE (person_id, from_date)
);
CREATE INDEX person_terms_sheet ON person_terms (sheet_id, person_id, from_date);

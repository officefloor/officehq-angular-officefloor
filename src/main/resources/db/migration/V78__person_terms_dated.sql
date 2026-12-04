-- A person's own terms recorded from a date: from that date on (until a later one) these terms apply in place of
-- the terms on the person row (which apply from the beginning of time); null terms: none from that date (their
-- grade's or the sheet's apply). At most one per from-date.
CREATE TABLE person_terms_dated (
    id        BIGINT AUTO_INCREMENT PRIMARY KEY,
    sheet_id  VARCHAR(200) NOT NULL,
    person_id BIGINT       NOT NULL,
    from_date DATE         NOT NULL,
    terms     INT,
    CONSTRAINT person_terms_dated_once UNIQUE (person_id, from_date)
);
CREATE INDEX person_terms_dated_sheet ON person_terms_dated (sheet_id, person_id);

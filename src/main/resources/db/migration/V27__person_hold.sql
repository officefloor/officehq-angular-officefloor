-- A person's holds: each from a date, to an optional date (inclusive; none: open-ended). A person may
-- have several over time. Only their OPEN (or PENDING) claims dated within a hold, and not bound by a
-- statement, are left out of the live totals. person.held is no longer used: a person held before
-- this change gets a hold from the beginning of time.
CREATE TABLE person_hold (
    id        BIGINT AUTO_INCREMENT PRIMARY KEY,
    sheet_id  VARCHAR(200) NOT NULL REFERENCES sheet (id) ON DELETE CASCADE,
    person_id BIGINT       NOT NULL REFERENCES person (id) ON DELETE CASCADE,
    from_date DATE         NOT NULL,
    to_date   DATE
);
CREATE INDEX person_hold_sheet ON person_hold (sheet_id, person_id, from_date);
INSERT INTO person_hold (sheet_id, person_id, from_date, to_date)
    SELECT sheet_id, id, DATE '1900-01-01', NULL FROM person WHERE held = TRUE;

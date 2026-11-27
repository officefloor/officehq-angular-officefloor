-- A person's holds: each from a date to an optional to-date (null = open-ended); a person may have several
-- over time. A person's OPEN (and PENDING) claims dated within a hold count in no live total, unless a
-- statement bound them. A person held before holds had dates keeps a hold over all their claims' dates.
CREATE TABLE person_hold (
    id        BIGINT AUTO_INCREMENT PRIMARY KEY,
    sheet_id  VARCHAR(200) NOT NULL REFERENCES sheet (id),
    person_id BIGINT       NOT NULL REFERENCES person (id),
    from_date DATE         NOT NULL,
    to_date   DATE
);
CREATE INDEX person_hold_sheet ON person_hold (sheet_id);
INSERT INTO person_hold (sheet_id, person_id, from_date, to_date)
    SELECT sheet_id, id, DATE '0001-01-01', NULL FROM person WHERE held = TRUE;
ALTER TABLE person DROP COLUMN held;

-- A person may have several holds over time, each from a date and optionally to a date (inclusive; null: open-ended).
-- Only their OPEN claims dated within a hold, and not bound by a statement, are left out of the live totals. A person
-- held before this change keeps an open-ended hold from the earliest date, so all their OPEN claims stay left out.
CREATE TABLE person_hold (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    sheet_id VARCHAR(200) NOT NULL REFERENCES sheet (id),
    person_id BIGINT NOT NULL REFERENCES person (id),
    from_date DATE NOT NULL,
    to_date DATE
);
CREATE INDEX person_hold_sheet ON person_hold (sheet_id, person_id, id);
INSERT INTO person_hold (sheet_id, person_id, from_date, to_date)
    SELECT sheet_id, id, DATE '1900-01-01', NULL FROM person WHERE held;
ALTER TABLE person DROP COLUMN held;

-- A hold runs from a date to an optional to-date (open-ended when null), and a person may have several
-- over time. Only a person's open claims dated within a hold, and not bound by a statement, are left out
-- of the live totals. A hold already recorded becomes one from the beginning of time (null from-date).
CREATE TABLE person_hold (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    sheet_id VARCHAR(200) NOT NULL REFERENCES sheet (id),
    person_id BIGINT NOT NULL REFERENCES person (id),
    from_date DATE,
    to_date DATE
);
CREATE INDEX person_hold_sheet ON person_hold (sheet_id, person_id, id);
INSERT INTO person_hold (sheet_id, person_id, from_date, to_date) SELECT sheet_id, id, NULL, NULL FROM person WHERE held;
ALTER TABLE person DROP COLUMN held;

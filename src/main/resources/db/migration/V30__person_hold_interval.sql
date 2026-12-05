-- A person's holds: each from a from-date to an optional to-date (inclusive; NULL = open-ended). A person may have
-- several over time; only their OPEN (and PENDING) claims dated within a hold, and not bound by a statement, are
-- left out of the live totals. A person held before holds had dates keeps a hold from the beginning of time.
CREATE TABLE person_hold (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    person_id BIGINT NOT NULL,
    from_date DATE NOT NULL,
    to_date DATE
);
INSERT INTO person_hold (person_id, from_date, to_date) SELECT id, DATE '0001-01-01', NULL FROM person WHERE held;
ALTER TABLE person DROP COLUMN held;

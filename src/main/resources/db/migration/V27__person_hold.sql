-- A person may have several holds over time, each from a date and to an optional date (inclusive;
-- none: open-ended). Only their OPEN claims dated within a hold are left out of the live totals; a
-- claim bound by a statement stays in them whatever its date. A hold ends on its to-date, so there
-- is no separate release. A person on hold before this change keeps one hold from the beginning of
-- time (no from-date) with no end.
CREATE TABLE person_hold (
  id        BIGINT AUTO_INCREMENT PRIMARY KEY,
  person_id BIGINT NOT NULL REFERENCES person(id) ON DELETE CASCADE,
  from_date DATE,
  to_date   DATE
);
CREATE INDEX person_hold_person ON person_hold(person_id, from_date);
INSERT INTO person_hold (person_id, from_date, to_date) SELECT id, NULL, NULL FROM person WHERE held;
ALTER TABLE person DROP COLUMN held;

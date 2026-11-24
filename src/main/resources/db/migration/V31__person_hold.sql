-- A hold is dated: from a from-date to an optional to-date (inclusive; NULL: open-ended), and a
-- person may have several over time. Only their OPEN (and PENDING) claims dated within a hold, and
-- not bound by a statement, are left out of the live totals. A person held before holds were dated
-- keeps a hold from the beginning of time (NULL from-date). person.held is no longer read.
CREATE TABLE person_hold (
  id         BIGINT AUTO_INCREMENT PRIMARY KEY,
  sheet_id   VARCHAR(200) NOT NULL REFERENCES sheet (id),
  person_id  BIGINT       NOT NULL REFERENCES person (id),
  from_date  DATE,
  to_date    DATE,
  created_by VARCHAR(200) NOT NULL,
  created_at TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX person_hold_sheet ON person_hold (sheet_id, person_id);
INSERT INTO person_hold (sheet_id, person_id, from_date, to_date, created_by)
  SELECT sheet_id, id, NULL, NULL, created_by FROM person WHERE held;

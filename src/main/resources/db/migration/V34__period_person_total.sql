-- Each person's due-total for a closed period, fixed (in cents) when the period was closed, for
-- every person on the sheet at that moment. Dropped when the period is reopened. A person added
-- after the closing has no row and shows 0.00 for it.
CREATE TABLE period_person_total (
  period_id  BIGINT NOT NULL REFERENCES period (id),
  person_id  BIGINT NOT NULL REFERENCES person (id),
  cents      BIGINT NOT NULL,
  PRIMARY KEY (period_id, person_id)
);

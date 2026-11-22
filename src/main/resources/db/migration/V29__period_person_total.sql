-- Closing a period fixes, for every person on the sheet at that moment, their due-total for it:
-- the due of their claims that count dated in it. A person added later has no row (shows 0.00).
-- Reopening the period removes its rows: the figures are live again.
CREATE TABLE period_person_total (
  sheet_id    VARCHAR(200) NOT NULL,
  period_name VARCHAR(100) NOT NULL,
  person_id   BIGINT NOT NULL REFERENCES person(id) ON DELETE CASCADE,
  total       DECIMAL(15, 2) NOT NULL,
  PRIMARY KEY (sheet_id, period_name, person_id),
  FOREIGN KEY (sheet_id, period_name) REFERENCES period(sheet_id, name) ON DELETE CASCADE
);

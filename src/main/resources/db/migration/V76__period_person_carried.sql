-- Closing (or soft-closing) a period also fixes, for every person on the sheet at that moment, their carried figure
-- for it: the due of their claims that count and belong to a period ending before it starts, still OPEN or PENDING at
-- the end of its last day. A person added later has no row (shows 0.00). Reopening removes the rows: live again.
CREATE TABLE period_person_carried (
  sheet_id    VARCHAR(200) NOT NULL,
  period_name VARCHAR(100) NOT NULL,
  person_id   BIGINT NOT NULL REFERENCES person(id) ON DELETE CASCADE,
  carried     DECIMAL(15, 2) NOT NULL,
  PRIMARY KEY (sheet_id, period_name, person_id),
  FOREIGN KEY (sheet_id, period_name) REFERENCES period(sheet_id, name) ON DELETE CASCADE
);

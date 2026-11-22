-- Opening balances pasted for a person and a period: each pasted line adds its amount to the person's opening for the
-- period, which is added to the person's carried figure for it (live while the period is open; fixed into the carried
-- figure when it is closed or soft-closed).
CREATE TABLE period_person_opening (
  sheet_id    VARCHAR(200) NOT NULL,
  period_name VARCHAR(100) NOT NULL,
  person_id   BIGINT NOT NULL REFERENCES person(id) ON DELETE CASCADE,
  amount      DECIMAL(15, 2) NOT NULL,
  PRIMARY KEY (sheet_id, period_name, person_id),
  FOREIGN KEY (sheet_id, period_name) REFERENCES period(sheet_id, name) ON DELETE CASCADE
);

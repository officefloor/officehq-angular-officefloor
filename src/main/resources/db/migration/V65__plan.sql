-- A person's plans: an amount (two decimals, 0.00 or more), a start date, every N days (1 or more) and an end date
-- (on or after the start), listed in the order added (by id).
CREATE TABLE plan (
  id          BIGINT AUTO_INCREMENT PRIMARY KEY,
  sheet_id    VARCHAR(200)   NOT NULL REFERENCES sheet(id) ON DELETE CASCADE,
  person_id   BIGINT         NOT NULL REFERENCES person(id) ON DELETE CASCADE,
  amount      DECIMAL(14, 2) NOT NULL CHECK (amount >= 0),
  start_date  DATE           NOT NULL,
  every_days  INT            NOT NULL CHECK (every_days >= 1),
  end_date    DATE           NOT NULL,
  CHECK (end_date >= start_date)
);
CREATE INDEX plan_sheet ON plan(sheet_id, id);
-- A plan date a plan has made its claim for: each plan date has at most one. A date refused when generating has no
-- row, so it is tried again next time.
CREATE TABLE plan_claim (
  plan_id   BIGINT       NOT NULL REFERENCES plan(id) ON DELETE CASCADE,
  plan_date DATE         NOT NULL,
  sheet_id  VARCHAR(200) NOT NULL,
  claim_id  BIGINT       NOT NULL,
  PRIMARY KEY (plan_id, plan_date)
);
CREATE INDEX plan_claim_sheet ON plan_claim(sheet_id);

-- A person's plans: an amount, a start date, every N days and an end date. Generating makes a DRAFT
-- claim for each plan date (the start, then every N days) up to the end and the sheet's today;
-- plan_claim records each date a plan has made its claim for, so a date is made only once.
CREATE TABLE plan (
  id         BIGINT AUTO_INCREMENT PRIMARY KEY,
  sheet_id   VARCHAR(200) NOT NULL REFERENCES sheet (id),
  person_id  BIGINT       NOT NULL REFERENCES person (id),
  cents      BIGINT       NOT NULL,
  start_on   DATE         NOT NULL,
  every_days INT          NOT NULL,
  end_on     DATE         NOT NULL,
  created_by VARCHAR(200) NOT NULL
);
CREATE INDEX plan_sheet ON plan (sheet_id, id);
CREATE TABLE plan_claim (
  plan_id  BIGINT NOT NULL REFERENCES plan (id),
  on_date  DATE   NOT NULL,
  claim_id BIGINT NOT NULL,
  PRIMARY KEY (plan_id, on_date)
);

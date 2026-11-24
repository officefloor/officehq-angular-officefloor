-- A retired person can be unretired: their retirement is then kept as a past retirement, from the
-- date they were retired from to the day they were unretired (the sheet's today then). A claim
-- dated after the from and before the to of a past retirement is refused, as one after a current
-- retirement is.
CREATE TABLE person_retirement (
  id         BIGINT AUTO_INCREMENT PRIMARY KEY,
  sheet_id   VARCHAR(200) NOT NULL REFERENCES sheet (id),
  person_id  BIGINT       NOT NULL REFERENCES person (id),
  from_date  DATE         NOT NULL,
  to_date    DATE         NOT NULL,
  created_by VARCHAR(200) NOT NULL,
  created_at TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX person_retirement_sheet ON person_retirement (sheet_id, person_id);

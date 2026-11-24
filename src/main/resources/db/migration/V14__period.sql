-- A sheet's periods: a name unique on the sheet and a from and to date, both inclusive. No two
-- periods of a sheet overlap (checked when one is added). A claim belongs to the period whose dates
-- contain its date, or to none.
CREATE TABLE period (
  id         BIGINT AUTO_INCREMENT PRIMARY KEY,
  sheet_id   VARCHAR(200) NOT NULL REFERENCES sheet (id),
  name       VARCHAR(200) NOT NULL,
  from_date  DATE         NOT NULL,
  to_date    DATE         NOT NULL,
  added_by   VARCHAR(200) NOT NULL,
  added_at   TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT period_name UNIQUE (sheet_id, name),
  CONSTRAINT period_dates CHECK (from_date <= to_date)
);

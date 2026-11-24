-- A rate per grade on a sheet: a percent with two decimals, kept in hundredths of a percent.
-- A grade with no row has no rate.
CREATE TABLE rate (
  sheet_id   VARCHAR(200) NOT NULL REFERENCES sheet (id),
  grade      VARCHAR(1)   NOT NULL,
  rate_bp    BIGINT       NOT NULL CHECK (rate_bp >= 0),
  set_by     VARCHAR(200) NOT NULL,
  set_at     TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (sheet_id, grade)
);

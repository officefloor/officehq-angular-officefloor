-- A rate is kept as versions: setting a rate for a grade and from-date that already have one keeps
-- the value it replaces in rate_version and makes the new value the next version. The rate row
-- holds the newest version (the one in force) and its number; a rate first set is version 1.
ALTER TABLE rate ADD COLUMN version INT NOT NULL DEFAULT 1;
CREATE TABLE rate_version (
  sheet_id   VARCHAR(200) NOT NULL REFERENCES sheet (id),
  grade      VARCHAR(1)   NOT NULL,
  from_date  DATE,
  version    INT          NOT NULL,
  rate_bp    BIGINT       NOT NULL,
  to_date    DATE,
  set_by     VARCHAR(200) NOT NULL,
  set_at     TIMESTAMP    NOT NULL,
  CONSTRAINT rate_version_key UNIQUE NULLS NOT DISTINCT (sheet_id, grade, from_date, version)
);

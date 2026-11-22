-- A rate is kept as versions. The rate row is the newest version of the grade's rate for its from-date (the one in
-- force) and carries its version number (1 for the first). Setting a rate for a grade and from-date that already
-- exist moves the value it replaces into rate_version and stores the new value with the next version number.
ALTER TABLE rate ADD COLUMN version INT DEFAULT 1 NOT NULL;
CREATE TABLE rate_version (
  id        BIGINT AUTO_INCREMENT PRIMARY KEY,
  sheet_id  VARCHAR(200)  NOT NULL REFERENCES sheet(id) ON DELETE CASCADE,
  grade     VARCHAR(1)    NOT NULL,
  from_date DATE,
  version   INT           NOT NULL,
  pct       DECIMAL(7, 2) NOT NULL,
  to_date   DATE
);
CREATE INDEX rate_version_rate ON rate_version(sheet_id, grade, from_date);

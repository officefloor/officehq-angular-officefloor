-- Periods on a sheet: a name unique on the sheet and an inclusive from/to date range. No two
-- periods on a sheet overlap (checked when one is added). A claim belongs to the period whose
-- dates contain its date, or to none — derived, not stored.
CREATE TABLE period (
  sheet_id  VARCHAR(200) NOT NULL REFERENCES sheet(id) ON DELETE CASCADE,
  name      VARCHAR(100) NOT NULL,
  from_date DATE NOT NULL,
  to_date   DATE NOT NULL,
  CHECK (from_date <= to_date),
  PRIMARY KEY (sheet_id, name)
);

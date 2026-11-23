-- A sheet's retired grades: people already on one keep it, but it cannot be chosen for a new person
-- or in an edit. A grade is retired on a sheet at most once.
CREATE TABLE sheet_retired_grade (
  sheet_id VARCHAR(200) NOT NULL REFERENCES sheet(id) ON DELETE CASCADE,
  grade    VARCHAR(10) NOT NULL,
  PRIMARY KEY (sheet_id, grade)
);

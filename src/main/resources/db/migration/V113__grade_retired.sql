-- The grades retired on a sheet. A retired grade cannot be chosen for a new person or in an edit;
-- people already on it keep it. A grade is retired on a sheet at most once.
CREATE TABLE sheet_grade_retired (
  id          BIGINT AUTO_INCREMENT PRIMARY KEY,
  sheet_id    VARCHAR(200) NOT NULL REFERENCES sheet (id),
  grade       VARCHAR(10)  NOT NULL,
  retired_by  VARCHAR(200) NOT NULL,
  UNIQUE (sheet_id, grade)
);

-- The grades retired on a sheet: a retired grade cannot be chosen for a new person or in an edit
-- (people already on it keep it). A grade is retired once; it stays retired.
CREATE TABLE grade_retired (
    sheet_id    VARCHAR(200) NOT NULL REFERENCES sheet (id),
    grade       VARCHAR(20)  NOT NULL,
    retired_by  VARCHAR(200) NOT NULL,
    retired_on  DATE,
    PRIMARY KEY (sheet_id, grade)
);

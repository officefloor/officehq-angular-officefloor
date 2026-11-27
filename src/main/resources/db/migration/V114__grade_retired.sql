-- The sheet's retired grades: a retired grade cannot be chosen for a new person or in an edit (people already on
-- it keep it). A grade is retired on a sheet at most once.
CREATE TABLE sheet_grade_retired (
    sheet_id VARCHAR(200) NOT NULL REFERENCES sheet (id),
    grade    VARCHAR(1)   NOT NULL,
    PRIMARY KEY (sheet_id, grade)
);
CREATE TABLE ASOF.sheet_grade_retired (
    sheet_id VARCHAR(400) NOT NULL,
    grade    VARCHAR(1)   NOT NULL
);
CREATE INDEX "ASOF_SHEET_GRADE_RETIRED_SHEET" ON ASOF.sheet_grade_retired (sheet_id);

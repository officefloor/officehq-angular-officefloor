-- The rate (a percent with two decimals) set for a grade on a sheet. A grade with no row has no
-- rate: its claims' due is n/a.
CREATE TABLE grade_rate (
    sheet_id VARCHAR(200) NOT NULL,
    grade    CHAR(1)      NOT NULL,
    rate     DECIMAL(5,2) NOT NULL,
    PRIMARY KEY (sheet_id, grade)
);

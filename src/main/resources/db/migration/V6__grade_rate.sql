-- The rate for each grade on a sheet: a percent with two decimals. A grade with no row has no rate.
CREATE TABLE grade_rate (
    sheet_id VARCHAR(200) NOT NULL REFERENCES sheet (id),
    grade    VARCHAR(1)   NOT NULL,
    rate     DECIMAL(7,2) NOT NULL CHECK (rate >= 0),
    PRIMARY KEY (sheet_id, grade)
);

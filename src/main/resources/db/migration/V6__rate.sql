-- The sheet's rate for each grade: a percent with two decimals, kept in hundredths of a percent
-- (basis points, 0 or more). A grade with no row has no rate.
CREATE TABLE rate (
    sheet_id VARCHAR(200) NOT NULL REFERENCES sheet (id),
    grade    VARCHAR(1)   NOT NULL,
    rate_bp  BIGINT       NOT NULL CHECK (rate_bp >= 0),
    PRIMARY KEY (sheet_id, grade)
);

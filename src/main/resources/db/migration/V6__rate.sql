-- The rate for a grade on a sheet: a percent (0.00 or more, two decimals). A grade has at most one
-- rate per sheet; setting it again replaces it. A grade with no row has no rate.
CREATE TABLE rate (
    sheet_id   VARCHAR(200)  NOT NULL REFERENCES sheet (id),
    grade      CHAR(1)       NOT NULL CHECK (grade IN ('A', 'B', 'C')),
    pct        DECIMAL(9, 2) NOT NULL CHECK (pct >= 0),
    set_by     VARCHAR(200)  NOT NULL,
    set_at     TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (sheet_id, grade)
);

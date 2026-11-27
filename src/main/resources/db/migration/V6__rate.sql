-- Each sheet's rate per grade: a percent with two decimals. A grade with no row has no rate, so
-- its claims' due and its people's due-total are n/a. Setting a grade's rate again replaces it.
CREATE TABLE rate (
    sheet_id VARCHAR(200)  NOT NULL REFERENCES sheet (id) ON DELETE CASCADE,
    grade    VARCHAR(1)    NOT NULL,
    pct      DECIMAL(5, 2) NOT NULL CHECK (pct >= 0 AND pct <= 100),
    PRIMARY KEY (sheet_id, grade)
);

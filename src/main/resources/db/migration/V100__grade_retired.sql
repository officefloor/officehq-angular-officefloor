-- A sheet's retired grades: people already on one keep it, but it cannot be chosen for anyone again.
CREATE TABLE grade_retired (
    sheet_id VARCHAR(200) NOT NULL REFERENCES sheet (id) ON DELETE CASCADE,
    grade    VARCHAR(10)  NOT NULL,
    PRIMARY KEY (sheet_id, grade)
);

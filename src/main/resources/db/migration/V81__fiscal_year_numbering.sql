-- Sheet-wide numbering restarts each fiscal year: a claim opened from now on (outside period numbering) is numbered
-- FY<yyyy>-<n>, counting from 1 within the fiscal year (by the sheet's fiscal start month) of the date that places
-- it in a period (its due-by), the sequence shared across the sheet's tree. Numbers already given stay.
-- The last number each sheet gave in each fiscal year; the tree's next number is one more than the largest of its
-- sheets' last numbers for that fiscal year.
CREATE TABLE claim_fy_seq (
    sheet_id VARCHAR(200) NOT NULL REFERENCES sheet (id),
    fy VARCHAR(10) NOT NULL,
    last_number INT NOT NULL,
    CONSTRAINT claim_fy_seq_key UNIQUE (sheet_id, fy)
);

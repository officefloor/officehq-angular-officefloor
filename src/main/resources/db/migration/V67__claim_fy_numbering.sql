-- Sheet-wide numbering restarts each fiscal year: a claim opened while period numbering is off is
-- numbered FY<yyyy>-<n>, counting from 1 within the fiscal year of its due-by (by the sheet's fiscal
-- start month), the sequence shared across the sheet tree. Numbers already given ("1", "2", ...) stay.
-- The last number handed out in each fiscal year's sequence on a sheet (fy: the year it is named by).
CREATE TABLE claim_fy_seq (
    sheet_id VARCHAR(200) NOT NULL,
    fy INT NOT NULL,
    last_number BIGINT NOT NULL,
    PRIMARY KEY (sheet_id, fy)
);

-- Sheet-wide numbering per fiscal year: a claim opened outside period numbering is numbered
-- <FY>-<n> (e.g. FY2026-3), counting from 1 within the fiscal year (by its sheet's fiscal start month)
-- of the date that places it in a period, the sequence shared across the sheet's tree. Each sheet keeps
-- the last number it gave in each fiscal year; the next is one after the largest across the tree.
-- Numbers already given (plain 1, 2, ...) stay; last_claim_number is no longer advanced.
CREATE TABLE fiscal_claim_number (
    sheet_id VARCHAR(255) NOT NULL,
    fiscal_year VARCHAR(16) NOT NULL,
    last_number BIGINT NOT NULL,
    PRIMARY KEY (sheet_id, fiscal_year)
);

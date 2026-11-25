-- The as-of view: every row written to a sheet's tables is recorded here, in the order written, with the sheet's
-- today when it was written (made_on; NULL for rows kept before this history began, which count for every date).
-- row_key names the row within its table; row_image is the row as it stood after the write (NULL: deleted). The
-- sheet as it stood at the end of a date is, per row, the last image recorded while the sheet's today was on or
-- before that date. Rows are recorded by the ChangeLogTrigger that SheetHistory attaches to every table at start-up.
CREATE TABLE change_log (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    sheet_id VARCHAR(200) NOT NULL,
    table_name VARCHAR(200) NOT NULL,
    row_key VARCHAR(4000) NOT NULL,
    row_image VARBINARY(1000000),
    made_on DATE
);
CREATE INDEX change_log_sheet ON change_log (sheet_id, id);

-- The sheet a sheet was cloned from (not dated): a grade with no rate in force on a date on the clone nor on its
-- parents uses the source's rate (with the source's own parents and source, and so on). Kept outside the as-of
-- history (no sheet_id column).
CREATE TABLE sheet_source (
    clone_id VARCHAR(200) PRIMARY KEY,
    source_id VARCHAR(200) NOT NULL
);

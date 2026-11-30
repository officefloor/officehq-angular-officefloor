-- The sheet a sheet names as its parent (not dated): a grade with no rate in force on a date on the
-- sheet takes its parent's rate for that grade and date, then the parent's parent, up to three levels
-- up. Keyed by child_id rather than sheet_id so an as-of view keeps the parent as it stands.
CREATE TABLE sheet_parent (
    child_id VARCHAR(200) PRIMARY KEY,
    parent_id VARCHAR(200) NOT NULL
);

-- A sheet's parent sheet (not dated): a grade with no rate in force on a date on the child uses the parent's rate,
-- then the parent's parent, up to three levels up. Kept outside the as-of history (no sheet_id column), so the
-- as-of view shows the parent named now.
CREATE TABLE sheet_parent (
    child_id VARCHAR(200) PRIMARY KEY,
    parent_id VARCHAR(200) NOT NULL
);

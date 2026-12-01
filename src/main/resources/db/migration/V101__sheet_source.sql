-- The sheet a sheet was cloned from (its source; not dated): a grade with no rate in force on a date on the
-- sheet nor on its parents takes its source's rate (then up the source's parents and its own source).
-- Keyed by clone_id rather than sheet_id so a clone of a clone does not copy it and an as-of view keeps it.
CREATE TABLE sheet_source (
    clone_id VARCHAR(200) PRIMARY KEY,
    source_id VARCHAR(200) NOT NULL
);

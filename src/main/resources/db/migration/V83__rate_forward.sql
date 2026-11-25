-- A rate saved with a from-date on or after the sheet's today is forward-only: it applies only to
-- claims added after it was saved. forward_after holds the highest claim id there was when it was
-- saved (NULL: the rate applies to every claim). A claim's added_seq is the id it was first added
-- under (kept when it is moved or copied to another sheet); NULL: its own id.
ALTER TABLE claim ADD COLUMN added_seq BIGINT;
ALTER TABLE rate ADD COLUMN forward_after BIGINT;
ALTER TABLE rate_version ADD COLUMN forward_after BIGINT;
-- The sheet's today a snapshot was taken on (the day moved to); NULL: not known. A view of the sheet
-- as of a date before it does not show the snapshot: it had not been taken then.
ALTER TABLE person_snapshot ADD COLUMN taken_on DATE;

-- A rate saved with a from-date on or after the sheet's today is forward-only: it applies only to
-- claims added after it was saved. forward_after holds the largest claim key when it was saved (null:
-- the rate applies to every claim). A claim's key is its id, or for a cloned claim (added_key) the
-- key of the claim it was cloned from, so a clone keeps the rates its original used.
ALTER TABLE rate ADD COLUMN forward_after BIGINT;
ALTER TABLE claim ADD COLUMN added_key BIGINT;

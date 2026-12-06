-- The sheet's today when a share was given (NULL for shares given before this was kept: shown at every as-of date).
-- An as-of view shows only the shares given on or before its date.
ALTER TABLE claim_share ADD COLUMN on_date DATE;

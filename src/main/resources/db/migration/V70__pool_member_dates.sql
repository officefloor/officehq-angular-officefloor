-- A pool membership may carry a from-date and a to-date (either may be null: open). A member whose
-- dates do not include the sheet's today is left out of its pool entirely: no share, no cut.
ALTER TABLE pool_member ADD COLUMN from_date DATE;
ALTER TABLE pool_member ADD COLUMN to_date DATE;

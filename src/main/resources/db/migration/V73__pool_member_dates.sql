-- A pool membership may carry a from-date and a to-date (either optional, inclusive; to never before from). A member
-- whose dates do not include the sheet's today is left out of its pool: not in the total share, no cut.
ALTER TABLE pool_member ADD COLUMN from_date DATE;
ALTER TABLE pool_member ADD COLUMN to_date DATE;

-- A pool membership (of a person or of another pool) may carry a from-date and a to-date (each optional, the
-- to-date not before the from-date); a member whose dates do not include the sheet's today is left out entirely.
ALTER TABLE pool_member ADD COLUMN from_date DATE;
ALTER TABLE pool_member ADD COLUMN to_date DATE;
ALTER TABLE pool_sub ADD COLUMN from_date DATE;
ALTER TABLE pool_sub ADD COLUMN to_date DATE;

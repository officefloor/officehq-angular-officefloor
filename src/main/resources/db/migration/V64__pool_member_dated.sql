-- A pool membership may be dated: from from_date to to_date (both inclusive, each optional). A member
-- whose dates do not include the sheet's today is left out of the pool: not in its total share, not in
-- its balance, and no cut.
ALTER TABLE pool_member ADD COLUMN from_date DATE;
ALTER TABLE pool_member ADD COLUMN to_date DATE;
ALTER TABLE pool_member ADD CONSTRAINT pool_member_dates
    CHECK (from_date IS NULL OR to_date IS NULL OR to_date >= from_date);

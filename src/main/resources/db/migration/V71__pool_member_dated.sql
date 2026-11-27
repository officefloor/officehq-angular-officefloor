-- A pool membership (a person's or a pool's) may run from a date and/or to a date (both inclusive; null = open).
-- A member whose dates do not include the sheet's today is left out of the pool entirely.
ALTER TABLE pool_member ADD COLUMN from_date DATE;
ALTER TABLE pool_member ADD COLUMN to_date DATE;
ALTER TABLE ASOF.pool_member ADD COLUMN from_date DATE;
ALTER TABLE ASOF.pool_member ADD COLUMN to_date DATE;
ALTER TABLE pool_sub ADD COLUMN from_date DATE;
ALTER TABLE pool_sub ADD COLUMN to_date DATE;
ALTER TABLE ASOF.pool_sub ADD COLUMN from_date DATE;
ALTER TABLE ASOF.pool_sub ADD COLUMN to_date DATE;

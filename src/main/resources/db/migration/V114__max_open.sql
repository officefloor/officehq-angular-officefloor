-- The sheet's maximum of open claims per person: a whole number, NULL for none. Not dated. Opening a claim is refused
-- when its person already has that many OPEN or PENDING claims.
ALTER TABLE sheet ADD COLUMN max_open INTEGER;

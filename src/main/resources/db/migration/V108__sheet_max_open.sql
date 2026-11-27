-- The most OPEN or PENDING claims a person may have (whole number; NULL = none; not dated): opening a claim for a
-- person who already has that many is refused.
ALTER TABLE sheet ADD COLUMN max_open INT;
ALTER TABLE ASOF.sheet ADD COLUMN max_open INT;

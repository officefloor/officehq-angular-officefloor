-- The sheet's maximum of OPEN or PENDING claims per person (NULL: none; not dated): opening a claim
-- for a person who already has that many is refused.
ALTER TABLE sheet ADD COLUMN max_open INT;

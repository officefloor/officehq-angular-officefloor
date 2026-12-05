-- Maximum of open claims per person (NULL: none, not dated): opening a claim is refused when its person already
-- has this many OPEN or PENDING claims.
ALTER TABLE sheet ADD COLUMN max_open INT;

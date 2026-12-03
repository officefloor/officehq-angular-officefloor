-- The most OPEN or PENDING claims a person may have at once: opening another is refused.
-- Not dated; NULL (blank) is none.
ALTER TABLE sheet ADD COLUMN max_open INT;

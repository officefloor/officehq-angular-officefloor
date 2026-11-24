-- The maximum of OPEN or PENDING claims per person (null: none). Not dated.
ALTER TABLE sheet ADD COLUMN max_open INTEGER;

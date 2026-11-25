-- A person's tags: trimmed, lower-cased, without repeats, sorted and comma joined; NULL when they have none.
ALTER TABLE person ADD COLUMN tags VARCHAR(1000);

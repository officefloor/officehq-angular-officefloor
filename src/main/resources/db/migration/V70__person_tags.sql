-- A person's tags: trimmed, lower-cased, no repeats, sorted and comma separated; null when none.
ALTER TABLE person ADD COLUMN tags VARCHAR(2000);

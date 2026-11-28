-- A person's tags: trimmed, lower-cased, no repeats, sorted, comma separated (null: none).
ALTER TABLE person ADD COLUMN tags VARCHAR(2000);

-- A person's tags: trimmed, lower-cased, without repeats, sorted and joined by commas; null for none.
ALTER TABLE person ADD COLUMN tags VARCHAR(2000);

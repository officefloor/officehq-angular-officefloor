-- A person may carry tags: lower-cased, trimmed, no repeats, stored sorted and comma separated. Null: none.
ALTER TABLE person ADD COLUMN tags VARCHAR(2000);

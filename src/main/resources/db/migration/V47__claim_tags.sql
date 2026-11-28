-- A claim's tags: trimmed, lower-cased, no repeats, sorted, comma separated (null: none); and every tag
-- it has ever carried, in the same form, so a tag once used on the sheet stays listed.
ALTER TABLE claim ADD COLUMN tags VARCHAR(2000);
ALTER TABLE claim ADD COLUMN tags_used VARCHAR(4000);

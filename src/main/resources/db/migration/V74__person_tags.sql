-- A person's tags: lower-cased, sorted, comma separated without spaces (NULL = none). Each is also noted in sheet_tag.
ALTER TABLE person ADD COLUMN tags VARCHAR(2000);

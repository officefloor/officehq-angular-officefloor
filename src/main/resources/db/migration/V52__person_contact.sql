-- A person's contact: trimmed and lower-cased (null: none). Unique among the people on a sheet.
ALTER TABLE person ADD COLUMN contact VARCHAR(200);

-- A person's name is unique on its sheet, compared without regard to case and ignoring spaces
-- before and after it. Names are stored trimmed; name_key holds the trimmed, lower-cased name.
UPDATE person SET name = TRIM(name);
ALTER TABLE person ADD COLUMN name_key VARCHAR(500);
UPDATE person SET name_key = LOWER(name);
ALTER TABLE person ALTER COLUMN name_key SET NOT NULL;
CREATE UNIQUE INDEX person_sheet_name_key ON person(sheet_id, name_key);

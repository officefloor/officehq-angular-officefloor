-- A person's name is unique on its sheet, compared without regard to case and ignoring surrounding
-- spaces. Names are stored trimmed; name_key is the comparison form, unique per sheet.
UPDATE person SET name = TRIM(name);
ALTER TABLE person ADD COLUMN name_key VARCHAR(500) GENERATED ALWAYS AS (LOWER(name));
ALTER TABLE person ADD CONSTRAINT person_sheet_name_unique UNIQUE (sheet_id, name_key);

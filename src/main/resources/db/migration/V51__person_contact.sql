-- A person's contact: stored trimmed and lower-cased; null: none. Unique on its sheet.
ALTER TABLE person ADD COLUMN contact VARCHAR(200);
CREATE UNIQUE INDEX person_sheet_contact ON person (sheet_id, contact);

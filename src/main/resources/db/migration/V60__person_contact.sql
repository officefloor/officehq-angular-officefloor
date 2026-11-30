-- A person's contact: stored trimmed and lower-cased, unique among the people of a sheet.
-- Null: the person has none.
ALTER TABLE person ADD COLUMN contact VARCHAR(500);
CREATE INDEX person_sheet_contact ON person (sheet_id, contact);

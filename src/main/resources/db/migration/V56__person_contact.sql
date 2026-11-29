-- A person may have a contact (stored trimmed and lower-cased; null for none), unique on the sheet.
-- The edit log keeps the contact each save gave, for the as-of view.
ALTER TABLE person ADD COLUMN contact VARCHAR(200);
CREATE UNIQUE INDEX person_contact_unique ON person (sheet_id, contact);
ALTER TABLE person_edit_log ADD COLUMN contact VARCHAR(200);

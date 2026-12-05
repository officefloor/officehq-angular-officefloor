-- A person's contact, stored trimmed and lower-cased (NULL: none); unique among the people on a sheet.
ALTER TABLE person ADD COLUMN contact VARCHAR(500) NULL;
CREATE UNIQUE INDEX person_sheet_contact ON person (sheet_id, contact);

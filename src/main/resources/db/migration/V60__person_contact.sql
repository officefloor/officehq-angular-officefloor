-- A person's contact (stored without surrounding spaces and lower-cased; NULL = none). A contact is unique
-- per sheet.
ALTER TABLE person ADD COLUMN contact VARCHAR(500);
ALTER TABLE ASOF.person ADD COLUMN contact VARCHAR(500);

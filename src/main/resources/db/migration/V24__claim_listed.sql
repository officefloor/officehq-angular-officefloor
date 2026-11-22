-- Claims are listed newest first by `listed`: a claim gets the next value when it is added, and again
-- when it is reassigned to another person, so a moved claim is listed as its new person's newest.
CREATE SEQUENCE claim_listed_seq START WITH 1;
ALTER TABLE claim ADD COLUMN listed BIGINT;
UPDATE claim SET listed = NEXT VALUE FOR claim_listed_seq ORDER BY id;
ALTER TABLE claim ALTER COLUMN listed SET DEFAULT NEXT VALUE FOR claim_listed_seq;
ALTER TABLE claim ALTER COLUMN listed SET NOT NULL;
CREATE INDEX claim_sheet_listed ON claim(sheet_id, listed);

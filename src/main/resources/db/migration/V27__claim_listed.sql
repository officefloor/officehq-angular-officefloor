-- Where a claim is listed under its person: claims are listed newest first by this key. A new claim
-- takes the next value; a claim moved to another person takes the next value again, so it is listed
-- as its new person's newest claim whatever its date.
CREATE SEQUENCE claim_listed_seq START WITH 1;
ALTER TABLE claim ADD COLUMN listed BIGINT DEFAULT NEXT VALUE FOR claim_listed_seq;
UPDATE claim SET listed = id;
ALTER TABLE claim ALTER COLUMN listed SET NOT NULL;

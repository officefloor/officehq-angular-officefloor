-- Where a claim stands in its person's list: claims are listed newest first by this key. A new claim
-- takes the next value; a claim moved to another person takes the next value too, so it is listed as
-- its new person's newest claim whatever its date.
CREATE SEQUENCE claim_listed_seq START WITH 1;
ALTER TABLE claim ADD COLUMN listed BIGINT;
UPDATE claim SET listed = id;
ALTER SEQUENCE claim_listed_seq RESTART WITH 1000000000;
ALTER TABLE claim ALTER COLUMN listed SET DEFAULT NEXT VALUE FOR claim_listed_seq;
ALTER TABLE claim ALTER COLUMN listed SET NOT NULL;

-- Where a claim stands in its person's list, newest first: taken from a sequence when the claim is
-- added, and taken again when the claim is moved to another person, so a moved claim is listed as
-- its new person's newest claim whatever its date. Claims are listed by it, highest first.
CREATE SEQUENCE claim_listed_seq START WITH 1;
ALTER TABLE claim ADD COLUMN listed BIGINT;
UPDATE claim SET listed = id;
ALTER TABLE claim ALTER COLUMN listed SET DEFAULT NEXT VALUE FOR claim_listed_seq;

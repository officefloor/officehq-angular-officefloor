-- A claim's place in its person's list (newest first): taken when it is added, and again when it is
-- moved to another person, so a moved claim lists first under its new person whatever its date.
CREATE SEQUENCE claim_listed_seq START WITH 1;
ALTER TABLE claim ADD COLUMN listed BIGINT DEFAULT NEXT VALUE FOR claim_listed_seq NOT NULL;

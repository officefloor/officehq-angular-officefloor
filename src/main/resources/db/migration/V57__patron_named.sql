-- A person's patrons carry shares, split in the order they were named: `named` orders them, taking the
-- next value when a patron is named (existing patrons keep their former order, by patron id).
CREATE SEQUENCE person_patron_named_seq START WITH 1;
ALTER TABLE person_patron ADD COLUMN named BIGINT;
UPDATE person_patron SET named = NEXT VALUE FOR person_patron_named_seq ORDER BY person_id, patron_id;
ALTER TABLE person_patron ALTER COLUMN named SET DEFAULT NEXT VALUE FOR person_patron_named_seq;
ALTER TABLE person_patron ALTER COLUMN named SET NOT NULL;

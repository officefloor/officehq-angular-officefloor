-- The order in which a person named their patrons: patron shares are split in this order, the
-- remainder going to the first named. A new patron takes the next value.
CREATE SEQUENCE person_patron_named_seq START WITH 1;
ALTER TABLE person_patron ADD COLUMN named BIGINT;
UPDATE person_patron SET named = patron_id;
ALTER SEQUENCE person_patron_named_seq RESTART WITH 1000000000;
ALTER TABLE person_patron ALTER COLUMN named SET DEFAULT NEXT VALUE FOR person_patron_named_seq;
ALTER TABLE person_patron ALTER COLUMN named SET NOT NULL;

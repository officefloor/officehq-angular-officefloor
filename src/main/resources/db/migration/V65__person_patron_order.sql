-- The order a person's patrons were named in (ascending named_seq): the first-named patron takes the remainder
-- of the 100.00 split equally among the patrons. Existing patrons are numbered in the order they are stored.
CREATE SEQUENCE person_patron_seq;
ALTER TABLE person_patron ADD COLUMN named_seq BIGINT DEFAULT NEXT VALUE FOR person_patron_seq NOT NULL;
ALTER TABLE ASOF.person_patron ADD COLUMN named_seq BIGINT;

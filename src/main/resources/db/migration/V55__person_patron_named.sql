-- The order a person's patrons were named in: patron shares are split in this order.
CREATE SEQUENCE person_patron_named_seq START WITH 1;
ALTER TABLE person_patron ADD COLUMN named BIGINT DEFAULT NEXT VALUE FOR person_patron_named_seq NOT NULL;

-- Patrons carry shares, split in the order they were named: each patron row records when it was named.
CREATE SEQUENCE patron_named_seq;
ALTER TABLE patron ADD COLUMN named BIGINT DEFAULT NEXT VALUE FOR patron_named_seq NOT NULL;

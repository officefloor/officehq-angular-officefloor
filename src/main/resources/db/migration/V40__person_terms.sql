-- A person may have their own terms in days (null for none). A claim's due-by is fixed when it is
-- created from the first of: the person's own terms, the terms of their grade, the sheet's terms.
ALTER TABLE person ADD COLUMN terms INT;

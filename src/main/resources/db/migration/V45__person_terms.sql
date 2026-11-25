-- A person's own terms: the number of days after its date a claim of theirs is due by; null when they have none
-- (their grade's terms, else the sheet's, apply).
ALTER TABLE person ADD COLUMN terms INT;

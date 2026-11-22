-- A person's own terms: the days after a claim's date by which it is due, ahead of their grade's
-- and the sheet's terms. NULL: none of their own.
ALTER TABLE person ADD COLUMN terms INT;

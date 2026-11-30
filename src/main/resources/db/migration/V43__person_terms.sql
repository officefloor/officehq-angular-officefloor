-- A person's own terms (days): when set, they fix the due-by of the person's new claims ahead of
-- the terms of their grade and the sheet's terms. Null: the person has none.
ALTER TABLE person ADD COLUMN terms INTEGER;

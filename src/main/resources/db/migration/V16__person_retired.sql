-- A person can be retired from a date: set at all, they count as retired (whatever the date), and
-- no claim of theirs dated after it can be added or edited.
ALTER TABLE person ADD COLUMN retired_from DATE;

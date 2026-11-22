-- A person can be retired from a date. Set means retired at once, whatever the date; claims dated
-- after it are refused, claims on or before it are allowed.
ALTER TABLE person ADD COLUMN retired_from DATE;

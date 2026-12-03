-- A person retired from a date; null while not retired. Set at all, they count as retired.
ALTER TABLE person ADD COLUMN retired_from DATE;

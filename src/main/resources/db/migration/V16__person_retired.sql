-- The date a person is retired from; null while not retired. Set means retired at once, whatever the date.
ALTER TABLE person ADD COLUMN retired_from DATE;

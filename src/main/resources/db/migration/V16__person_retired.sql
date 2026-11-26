-- The date a person is retired from; null = not retired. A person with a date set counts as retired at
-- once, whatever the date; a claim dated after it is refused.
ALTER TABLE person ADD COLUMN retired_from DATE;

-- The sheet's today each statement was taken on. A statement taken as of an earlier date carries that date as its
-- statement date, but it was taken on the sheet's today: a person's statement lines are listed in the order they
-- were taken (by this, then by id), so one taken as of an earlier date shows after the ones taken before it. A
-- statement kept before this was recorded was taken on its own statement date.
ALTER TABLE person_statement ADD COLUMN taken_on DATE;
UPDATE person_statement SET taken_on = statement_date WHERE taken_on IS NULL;
ALTER TABLE person_statement ALTER COLUMN taken_on SET NOT NULL;

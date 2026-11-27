-- A period's cap on open claims per person (a whole number, 1 or more; NULL = none): a claim whose due-by is in
-- the period cannot be opened while its person already has that many OPEN or PENDING claims in it.
ALTER TABLE period ADD COLUMN claim_cap INT;
ALTER TABLE ASOF.period ADD COLUMN claim_cap INT;

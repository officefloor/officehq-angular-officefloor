-- A period's cap on open claims per person (NULL: none): opening a claim whose due-by falls in the
-- period is refused while its person already has that many OPEN or PENDING claims in it.
ALTER TABLE period ADD COLUMN claim_cap INT;

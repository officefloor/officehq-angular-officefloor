-- A period's cap on each person's OPEN or PENDING claims in it; NULL: none.
ALTER TABLE period ADD COLUMN claim_cap INT;

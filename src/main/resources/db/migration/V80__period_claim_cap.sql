-- The most OPEN or PENDING claims a person may have in the period (by due-by); NULL (blank) is none.
ALTER TABLE period ADD COLUMN claim_cap INT;

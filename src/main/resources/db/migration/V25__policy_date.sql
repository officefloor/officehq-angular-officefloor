-- A sheet's policy date: a claim dated before it rounds half up, one dated on or after it rounds
-- half to even. NULL (blank) means the sheet's today.
ALTER TABLE sheet ADD COLUMN policy_date DATE;

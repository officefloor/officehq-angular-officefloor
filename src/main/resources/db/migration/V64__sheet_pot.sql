-- The pot: an amount (two decimals) shared out among the members of each balanced pool by their shares.
-- Not dated; NULL (blank) is none.
ALTER TABLE sheet ADD COLUMN pot DECIMAL(15, 2);

-- The sheet's pot: two decimals, NULL when none. Not dated. Each member of a balanced pool shows a cut of it.
ALTER TABLE sheet ADD COLUMN pot DECIMAL(19, 2);

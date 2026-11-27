-- The pot (two decimals, 0.00 or more; NULL = none; not dated): split across each balanced pool's members as cuts.
ALTER TABLE sheet ADD COLUMN pot DECIMAL(14, 2);
ALTER TABLE ASOF.sheet ADD COLUMN pot DECIMAL(14, 2);

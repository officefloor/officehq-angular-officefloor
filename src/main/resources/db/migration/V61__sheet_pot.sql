-- The sheet's pot (two decimals; null: none). Not dated. A balanced pool splits it among its members
-- by share as their cuts.
ALTER TABLE sheet ADD COLUMN pot NUMERIC(14, 2);

-- A sheet's cap: a person's due-total is at most it (two decimals; null: no cap). The excess over it
-- is shown on the person.
ALTER TABLE sheet ADD COLUMN cap DECIMAL(12,2);

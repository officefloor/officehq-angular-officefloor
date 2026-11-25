-- The sheet's cap: a person's due-total is at most it (the rest is their excess); NULL means no cap.
ALTER TABLE sheet ADD COLUMN cap DECIMAL(19, 2);

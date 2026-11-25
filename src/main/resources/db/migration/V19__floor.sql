-- The sheet's floor: a claim's live due is at least it. Starts at 1.00.
ALTER TABLE sheet ADD COLUMN floor DECIMAL(19, 2) NOT NULL DEFAULT 1.00;

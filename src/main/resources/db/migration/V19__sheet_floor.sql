-- The sheet's floor: a claim's live due is at least it. Starts at 1.00.
ALTER TABLE sheet ADD COLUMN due_floor DECIMAL(14, 2) NOT NULL DEFAULT 1.00;

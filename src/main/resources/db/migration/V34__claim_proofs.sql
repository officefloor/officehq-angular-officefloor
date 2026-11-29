-- A claim carries a count of the proofs added to it (one at a time, never removed). A claim whose due
-- is above the sheet's proof threshold in force on its date cannot be settled or approved with none.
ALTER TABLE claim ADD COLUMN proofs INT DEFAULT 0 NOT NULL;

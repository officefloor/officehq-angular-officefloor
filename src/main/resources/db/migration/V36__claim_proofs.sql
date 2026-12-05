-- How many proofs a claim has. A claim whose due is above the sheet's proof threshold (a dated setting,
-- key proof-threshold, cents; null: none) in force on its date cannot be settled or approved while it is 0.
ALTER TABLE claim ADD COLUMN proofs INT NOT NULL DEFAULT 0;

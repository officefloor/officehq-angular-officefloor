-- Proofs: how many proofs were added to a claim (raised by one at a time). A claim whose due is above the sheet's
-- proof threshold in force on its date (a dated setting, key 'proof-threshold') cannot be settled or approved at 0.
ALTER TABLE claim ADD COLUMN proofs INT NOT NULL DEFAULT 0;

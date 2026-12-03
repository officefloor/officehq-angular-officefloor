-- A claim's proofs count: raised by one at a time on a claim that is not SETTLED or VOID. A claim whose due is
-- above the proof threshold (a dated setting) in force on its date cannot be settled or approved while it is 0.
ALTER TABLE claim ADD COLUMN proofs INT NOT NULL DEFAULT 0;

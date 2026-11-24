-- How many proofs a claim carries, raised by one at a time. While a claim's due is above the proof
-- threshold in force on its date (setting_value key proof-threshold, cents; NULL: none) it cannot be
-- settled or approved with no proof.
ALTER TABLE claim ADD COLUMN proofs INT DEFAULT 0 NOT NULL;

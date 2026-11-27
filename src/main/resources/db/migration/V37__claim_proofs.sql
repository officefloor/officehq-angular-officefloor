-- A claim's proofs count, raised by one at a time (not on a SETTLED or VOID claim). A claim whose due is above
-- the sheet's proof threshold (a dated setting, key proof-threshold; NULL = none) in force on its date cannot be
-- settled or approved while it is 0.
ALTER TABLE claim ADD COLUMN proofs INT DEFAULT 0 NOT NULL;

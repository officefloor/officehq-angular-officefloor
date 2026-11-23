-- A claim's proofs count: raised by one at a time (not on a SETTLED or VOID claim). With the sheet's
-- proof-threshold setting (a dated sheet_setting key; null: none), a claim whose due is above the
-- threshold in force on its date cannot be settled or approved while its proofs count is 0.
ALTER TABLE claim ADD COLUMN proofs INT DEFAULT 0 NOT NULL;

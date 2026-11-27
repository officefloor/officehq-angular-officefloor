-- A proof has a kind, receipt or photo (receipt when none is chosen). The claim's proofs count stays the total;
-- proofs_photo counts its photo proofs, the rest (proofs - proofs_photo) are receipts, so proofs added before kinds
-- count as receipts.
ALTER TABLE claim ADD COLUMN proofs_photo INT DEFAULT 0 NOT NULL;
ALTER TABLE ASOF.claim ADD COLUMN proofs_photo INT DEFAULT 0 NOT NULL;
-- The sheet's proof kinds (a comma separated list of kinds; NULL = none; not dated): while set, a claim above the
-- proof threshold needs at least one proof of each listed kind before it can be settled or approved.
ALTER TABLE sheet ADD COLUMN proof_kinds VARCHAR(200);
ALTER TABLE ASOF.sheet ADD COLUMN proof_kinds VARCHAR(200);

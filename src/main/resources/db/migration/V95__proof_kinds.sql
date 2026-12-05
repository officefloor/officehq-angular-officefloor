-- A proof has a kind, receipt or photo (receipt when none is chosen): how many of a claim's proofs are photos
-- (the rest are receipts). The sheet's proof kinds (not dated; comma separated; null: none): while set, a claim
-- above the proof threshold needs at least one proof of each listed kind before it can be settled or approved.
ALTER TABLE claim ADD COLUMN proofs_photo INT NOT NULL DEFAULT 0;
ALTER TABLE sheet ADD COLUMN proof_kinds VARCHAR(200);

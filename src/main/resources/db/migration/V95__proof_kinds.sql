-- A proof's kind: receipt (the default) or photo. A claim keeps its photo proofs count beside its proofs
-- count (receipts are the rest). The sheet's proof kinds (comma separated, null: none): while set, a claim
-- above the proof threshold needs at least one proof of each listed kind before it can be settled or approved.
ALTER TABLE claim ADD COLUMN photo_proofs INT DEFAULT 0 NOT NULL;
ALTER TABLE sheet ADD COLUMN proof_kinds VARCHAR(200);

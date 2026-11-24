-- A proof's kind, receipt or photo (receipt when none is chosen): a claim counts its proofs of each
-- kind beside its total. Proofs given before kinds existed count as receipts.
ALTER TABLE claim ADD COLUMN proof_receipts INT DEFAULT 0 NOT NULL;
ALTER TABLE claim ADD COLUMN proof_photos INT DEFAULT 0 NOT NULL;
UPDATE claim SET proof_receipts = proofs;
-- The sheet's proof kinds (null: none), comma separated; not dated. While set, a claim above the
-- proof threshold needs at least one proof of each listed kind before it can be settled or approved.
ALTER TABLE sheet ADD COLUMN proof_kinds VARCHAR(255);

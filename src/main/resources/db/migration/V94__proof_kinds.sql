-- A proof has a kind, receipt or photo: photo_proofs counts a claim's photo proofs (its receipts are
-- proofs less photo_proofs). The sheet's proof kinds (comma separated, NULL: none; not dated): while
-- set, a claim above the proof threshold needs at least one proof of each listed kind.
ALTER TABLE claim ADD COLUMN photo_proofs INT DEFAULT 0 NOT NULL;
ALTER TABLE sheet ADD COLUMN proof_kinds VARCHAR(100);

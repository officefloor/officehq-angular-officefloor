-- Proof kinds: each proof is a receipt or a photo. proofs stays the total; proofs_photo counts the photos among
-- them (the rest, earlier proofs included, are receipts). The sheet's proof kinds (not dated; NULL: none) is a comma
-- separated list of kinds a claim above the proof threshold needs at least one of each of before it is settled or
-- approved.
ALTER TABLE claim ADD COLUMN proofs_photo INT NOT NULL DEFAULT 0;
ALTER TABLE sheet ADD COLUMN proof_kinds VARCHAR(100);

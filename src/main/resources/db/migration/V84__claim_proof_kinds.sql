-- A proof has a kind, receipt or photo: a claim's proofs count all its proofs, proof_photos those of kind
-- photo; the rest are receipts (every proof added before kinds existed is a receipt).
ALTER TABLE claim ADD COLUMN proof_photos INT NOT NULL DEFAULT 0;

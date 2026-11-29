-- A proof has a kind, receipt or photo. The claim keeps its total count of proofs and, of those, how
-- many are photos: the rest are receipts (every proof added before kinds is a receipt).
ALTER TABLE claim ADD COLUMN proof_photos INT DEFAULT 0 NOT NULL;

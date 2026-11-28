-- A proof has a kind, receipt or photo (receipt when none is chosen). The claim keeps its total
-- proofs count; proofs_photo counts the photos among them, the rest are receipts.
ALTER TABLE claim ADD COLUMN proofs_photo INT NOT NULL DEFAULT 0;

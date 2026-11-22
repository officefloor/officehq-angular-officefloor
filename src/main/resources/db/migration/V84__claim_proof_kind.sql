-- How many of a claim's proofs are photos; the rest of its proofs are receipts (a proof added with no kind is a receipt).
ALTER TABLE claim ADD COLUMN proofs_photo INT DEFAULT 0 NOT NULL;

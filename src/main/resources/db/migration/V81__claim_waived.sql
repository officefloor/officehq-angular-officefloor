-- A steward may waive a claim's late charge: waived: true from then on, and the claim bears no late charge.
ALTER TABLE claim ADD COLUMN waived BOOLEAN DEFAULT FALSE NOT NULL;

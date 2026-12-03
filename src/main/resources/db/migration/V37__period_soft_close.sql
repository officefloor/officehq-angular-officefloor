-- A period can be soft-closed: closed is TRUE (its due-total and each person's figure for it are fixed
-- in closed_total and period_person_total) and soft is TRUE, but claims dated inside it can still be
-- added, edited, opened, settled and voided. Closing it (fixing the figures afresh) clears soft;
-- reopening clears both.
ALTER TABLE period ADD COLUMN soft BOOLEAN DEFAULT FALSE NOT NULL;
-- A claim added while the period its date lies in was soft-closed is a late entry (kept for good).
ALTER TABLE claim ADD COLUMN late_entry BOOLEAN DEFAULT FALSE NOT NULL;

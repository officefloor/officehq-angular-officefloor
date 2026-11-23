-- A soft-closed period: closed is true and soft_closed is true. Its due-total (closed_total) and each
-- person's figure for it (period_person_total) are fixed as for a close, but claims dated in it can
-- still be added, edited, opened, settled and voided. Closing it fixes the figures afresh and clears
-- soft_closed; reopening clears both.
ALTER TABLE period ADD COLUMN soft_closed BOOLEAN DEFAULT FALSE NOT NULL;
-- A late entry: a claim added while the period containing its date was soft-closed.
ALTER TABLE claim ADD COLUMN late_entry BOOLEAN DEFAULT FALSE NOT NULL;

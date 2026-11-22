-- A period can be soft-closed: its due-total (closed_total) and each person's figure for it
-- (period_person_total) are fixed at that moment, but claims dated in it can still change
-- (closed stays FALSE). A soft-closed period can be closed (fixing the figures afresh) or reopened.
ALTER TABLE period ADD COLUMN soft_closed BOOLEAN DEFAULT FALSE NOT NULL;
-- A claim added while the period its date falls in is soft-closed is a late entry.
ALTER TABLE claim ADD COLUMN late_entry BOOLEAN DEFAULT FALSE NOT NULL;

-- A period can be soft-closed: its due-total (closed_total) and each person's figure for it
-- (period_person_total) are fixed at that moment, but it is not closed: claims dated inside it can still
-- be added, edited, opened, settled and voided. Closing or reopening it clears soft_closed.
ALTER TABLE period ADD COLUMN soft_closed BOOLEAN DEFAULT FALSE NOT NULL;
-- A claim added while the period its date falls in was soft-closed is a late entry.
ALTER TABLE claim ADD COLUMN late_entry BOOLEAN DEFAULT FALSE NOT NULL;

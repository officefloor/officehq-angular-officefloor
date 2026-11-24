-- A period can be soft-closed: its due-total (closed_cents) and every person's figure for it
-- (period_person_total) are fixed, yet its claims can still change. A hard close clears it.
ALTER TABLE period ADD COLUMN soft BOOLEAN DEFAULT FALSE NOT NULL;
-- A claim added while its period was soft-closed is a late entry.
ALTER TABLE claim ADD COLUMN late_entry BOOLEAN DEFAULT FALSE NOT NULL;

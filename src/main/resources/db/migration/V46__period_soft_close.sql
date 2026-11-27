-- A soft-closed period keeps its due-total (closed_total) and each person's figure (period_person_total) as
-- they were when it was soft-closed, but claims dated in it can still change. A claim added while its period
-- is soft-closed is a late entry.
ALTER TABLE period ADD COLUMN soft_closed BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE claim ADD COLUMN late_entry BOOLEAN NOT NULL DEFAULT FALSE;

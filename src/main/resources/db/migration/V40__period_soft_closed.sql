-- Soft-closing a period: soft_closed is true while it is soft-closed. Its due-total (closed_total) and
-- each person's (period_person_total) are fixed then, but claims dated inside it can still change.
-- A full close or a reopen clears it.
ALTER TABLE period ADD COLUMN soft_closed BOOLEAN DEFAULT FALSE NOT NULL;
-- Whether a claim was added while the period containing its date was soft-closed.
ALTER TABLE claim ADD COLUMN late_entry BOOLEAN DEFAULT FALSE NOT NULL;

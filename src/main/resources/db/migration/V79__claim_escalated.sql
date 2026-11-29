-- A claim is escalated at most once ever: set when a reminder came at least the sheet's escalation gap
-- after the previous one.
ALTER TABLE claim ADD COLUMN escalated BOOLEAN NOT NULL DEFAULT FALSE;

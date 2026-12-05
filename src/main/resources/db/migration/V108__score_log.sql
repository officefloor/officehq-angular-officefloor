-- The sheet's score log switch (not dated). While on, changing the sheet's today audits one SCORE line per person,
-- in list order, with their score as it stood on the day being left, before the SNAPSHOT lines.
ALTER TABLE sheet ADD COLUMN score_log BOOLEAN NOT NULL DEFAULT FALSE;

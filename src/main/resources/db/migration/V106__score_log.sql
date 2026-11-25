-- The sheet's score log switch (not dated): while on, a today change writes one SCORE line per
-- person, in list order, with their score on the day being left.
ALTER TABLE sheet ADD COLUMN score_log BOOLEAN NOT NULL DEFAULT FALSE;

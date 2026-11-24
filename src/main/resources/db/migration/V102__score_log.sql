-- The sheet's score log switch (on or off). Not dated. While on, a change of the sheet's today writes one
-- SCORE line per person, in list order, before its SNAPSHOT lines.
ALTER TABLE sheet ADD COLUMN score_log BOOLEAN NOT NULL DEFAULT FALSE;

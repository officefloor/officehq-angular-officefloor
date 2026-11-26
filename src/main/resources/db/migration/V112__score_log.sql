-- The sheet's score log switch: TRUE while on (blank: off). Not dated. While on, changing the sheet's today writes a
-- SCORE line per person, before the SNAPSHOT lines.
ALTER TABLE sheet ADD COLUMN score_log BOOLEAN NOT NULL DEFAULT FALSE;

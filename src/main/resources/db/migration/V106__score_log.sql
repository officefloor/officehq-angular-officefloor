-- The score log switch (on or blank; not dated): while on, moving the today writes a SCORE line per person.
ALTER TABLE sheet ADD COLUMN score_log BOOLEAN DEFAULT FALSE NOT NULL;
ALTER TABLE ASOF.sheet ADD COLUMN score_log BOOLEAN DEFAULT FALSE NOT NULL;

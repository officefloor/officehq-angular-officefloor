-- The score thresholds (whole numbers; null = blank; not dated): while both are set each person shows a band.
ALTER TABLE sheet ADD COLUMN score_mid INT;
ALTER TABLE ASOF.sheet ADD COLUMN score_mid INT;
ALTER TABLE sheet ADD COLUMN score_high INT;
ALTER TABLE ASOF.sheet ADD COLUMN score_high INT;

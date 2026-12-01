-- Score thresholds: whole numbers, not dated; NULL (blank) is unset. While both are set, each person shows a
-- band: HIGH when their score is at or above score_high, MID when at or above score_mid, else LOW.
ALTER TABLE sheet ADD COLUMN score_mid INT;
ALTER TABLE sheet ADD COLUMN score_high INT;

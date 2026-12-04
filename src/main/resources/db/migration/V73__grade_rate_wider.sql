-- A rate may be up to 99999.99 (a percent with two decimals).
ALTER TABLE grade_rate ALTER COLUMN rate SET DATA TYPE DECIMAL(7,2);
ALTER TABLE grade_rate_version ALTER COLUMN rate SET DATA TYPE DECIMAL(7,2);

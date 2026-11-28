-- A grade is a code of one to three capital letters (A, B and C, or one a sheet adds).
ALTER TABLE person ALTER COLUMN grade SET DATA TYPE VARCHAR(10);
ALTER TABLE person_grade ALTER COLUMN grade SET DATA TYPE VARCHAR(10);
ALTER TABLE rate ALTER COLUMN grade SET DATA TYPE VARCHAR(10);
ALTER TABLE rate_version ALTER COLUMN grade SET DATA TYPE VARCHAR(10);

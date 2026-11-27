-- A rate is kept as versions: setting a rate for a grade and from-date that already has one keeps the old row
-- and adds a new one with the next version (1, 2, ...). The rate in force is the newest (highest) version.
ALTER TABLE grade_rate ADD COLUMN version INT NOT NULL DEFAULT 1;
ALTER TABLE ASOF.grade_rate ADD COLUMN version INT NOT NULL DEFAULT 1;

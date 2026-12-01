-- A rate is kept as versions: the rate row holds the newest version (the one in force) and its
-- version number; setting a rate for a grade and from-date that already exist keeps the value it
-- replaces in rate_version and bumps the number.
ALTER TABLE rate ADD COLUMN version INT DEFAULT 1 NOT NULL;
CREATE TABLE rate_version (
    sheet_id VARCHAR(200) NOT NULL REFERENCES sheet (id),
    grade VARCHAR(1) NOT NULL,
    from_date DATE,
    version INT NOT NULL,
    rate DECIMAL(5, 2) NOT NULL,
    to_date DATE
);

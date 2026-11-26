-- A rate is kept as versions: setting a rate for a grade and from-date that already has one keeps the value it
-- replaces as an older version and makes the new value the newest. The rate row holds the newest version (the one in
-- force) and its version number (1 for the first); rate_version holds every older version.
ALTER TABLE rate ADD COLUMN version INT DEFAULT 1 NOT NULL;
CREATE TABLE rate_version (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    sheet_id VARCHAR(200) NOT NULL REFERENCES sheet (id),
    grade CHAR(1) NOT NULL,
    from_date DATE,
    version INT NOT NULL,
    rate DECIMAL(5, 2) NOT NULL,
    to_date DATE
);
CREATE INDEX rate_version_sheet ON rate_version (sheet_id, grade, from_date);

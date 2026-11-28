-- A rate is kept as versions. Setting a rate for a grade and from-date that already exist keeps the
-- value it replaces as an older version (in rate_version) and makes the new value the rate row's
-- newest version. The rate row always holds the newest version, which is the rate in force; its
-- version is how many versions the rate has (1 when it was set once).
ALTER TABLE rate ADD COLUMN version INT NOT NULL DEFAULT 1;
CREATE TABLE rate_version (
    id        BIGINT AUTO_INCREMENT PRIMARY KEY,
    sheet_id  VARCHAR(200)  NOT NULL REFERENCES sheet (id) ON DELETE CASCADE,
    grade     VARCHAR(1)    NOT NULL,
    from_date DATE,
    version   INT           NOT NULL,
    pct       DECIMAL(5, 2) NOT NULL,
    to_date   DATE
);
CREATE INDEX rate_version_sheet_grade ON rate_version (sheet_id, grade, from_date, version);

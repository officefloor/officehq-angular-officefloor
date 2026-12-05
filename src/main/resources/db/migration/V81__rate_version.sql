-- A rate is kept as versions: setting a rate for a grade and from-date already there keeps the value it
-- replaces as an older version. The rate row holds the newest version (the one in force) and its number
-- (1 for the first); rate_version holds the older ones.
ALTER TABLE rate ADD COLUMN version INT NOT NULL DEFAULT 1;

CREATE TABLE rate_version (
    id        BIGSERIAL    PRIMARY KEY,
    sheet_id  VARCHAR(200) NOT NULL REFERENCES sheet (id),
    grade     VARCHAR(1)   NOT NULL,
    from_date DATE,
    version   INT          NOT NULL,
    rate_bp   BIGINT       NOT NULL,
    to_date   DATE
);
CREATE INDEX rate_version_sheet ON rate_version (sheet_id, grade, from_date);

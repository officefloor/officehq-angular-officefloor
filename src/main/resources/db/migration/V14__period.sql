-- Each sheet's periods: a name unique on the sheet and a from and to date, both inclusive
-- (from <= to). No two periods of a sheet overlap (the server keeps this). A claim belongs to the
-- period whose dates contain its date, or to none.
CREATE TABLE period (
    sheet_id  VARCHAR(200) NOT NULL REFERENCES sheet (id) ON DELETE CASCADE,
    name      VARCHAR(200) NOT NULL,
    from_date DATE         NOT NULL,
    to_date   DATE         NOT NULL,
    CHECK (from_date <= to_date),
    PRIMARY KEY (sheet_id, name)
);
CREATE INDEX period_sheet_from ON period (sheet_id, from_date);

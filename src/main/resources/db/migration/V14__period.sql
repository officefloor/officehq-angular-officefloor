-- A sheet's periods: a name (unique on the sheet, ignoring case) and a from and to date, inclusive.
-- No two periods of a sheet overlap (kept by the store). A claim belongs to the period whose dates
-- contain its date, or to none.
CREATE TABLE period (
    id        BIGINT AUTO_INCREMENT PRIMARY KEY,
    sheet_id  VARCHAR(200) NOT NULL REFERENCES sheet (id),
    name      VARCHAR(200) NOT NULL,
    from_date DATE         NOT NULL,
    to_date   DATE         NOT NULL,
    CHECK (to_date >= from_date)
);
CREATE INDEX period_sheet ON period (sheet_id, from_date);

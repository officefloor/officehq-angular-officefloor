-- A period on a sheet: a name (unique on the sheet, ignoring case) and a from and to date, both
-- inclusive. No two periods on a sheet overlap. A claim belongs to the period whose dates contain
-- its date, or to none.
CREATE TABLE period (
    id         BIGINT        AUTO_INCREMENT PRIMARY KEY,
    sheet_id   VARCHAR(200)  NOT NULL REFERENCES sheet (id),
    name       VARCHAR(200)  NOT NULL,
    name_key   VARCHAR(200)  GENERATED ALWAYS AS (LOWER(name)),
    from_date  DATE          NOT NULL,
    to_date    DATE          NOT NULL,
    added_by   VARCHAR(200)  NOT NULL,
    added_at   TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CHECK (from_date <= to_date)
);
CREATE UNIQUE INDEX period_sheet_name ON period (sheet_id, name_key);
CREATE INDEX period_sheet_from ON period (sheet_id, from_date);

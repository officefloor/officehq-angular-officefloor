-- Periods of a sheet: a name unique on the sheet (ignoring case) and a from and to date, inclusive. No two
-- periods of a sheet overlap (checked when one is added). A claim belongs to the period containing its date.
CREATE TABLE period (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    sheet_id VARCHAR(200) NOT NULL REFERENCES sheet (id),
    name VARCHAR(200) NOT NULL,
    name_key VARCHAR(200) GENERATED ALWAYS AS (LOWER(name)),
    from_date DATE NOT NULL,
    to_date DATE NOT NULL,
    CHECK (from_date <= to_date),
    CONSTRAINT period_name UNIQUE (sheet_id, name_key)
);

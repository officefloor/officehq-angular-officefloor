-- A claim's tags: trimmed, lower-cased, no repeats, sorted and comma separated; null when none.
ALTER TABLE claim ADD COLUMN tags VARCHAR(2000);
-- Every tag ever used on a sheet's claims.
CREATE TABLE sheet_tag (
    sheet_id VARCHAR(200) NOT NULL REFERENCES sheet(id),
    tag VARCHAR(255) NOT NULL,
    PRIMARY KEY (sheet_id, tag)
);

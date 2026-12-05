-- A claim's tags: lower-cased, sorted, comma separated without spaces (NULL = none).
ALTER TABLE claim ADD COLUMN tags VARCHAR(2000);

-- Every tag ever given to a claim on a sheet, kept even when no claim carries it any more.
CREATE TABLE sheet_tag (
    sheet_id VARCHAR(200) NOT NULL REFERENCES sheet (id),
    tag VARCHAR(2000) NOT NULL,
    PRIMARY KEY (sheet_id, tag)
);

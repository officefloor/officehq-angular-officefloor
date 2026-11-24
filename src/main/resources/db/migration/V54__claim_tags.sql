-- The claim's tags: trimmed, lower-cased, without repeats, sorted and comma joined; NULL when it has none.
ALTER TABLE claim ADD COLUMN tags VARCHAR(1000);
-- Every tag ever used on a sheet, kept after the last claim carrying it drops it.
CREATE TABLE sheet_tag (
    sheet_id VARCHAR(255) NOT NULL,
    tag VARCHAR(255) NOT NULL,
    PRIMARY KEY (sheet_id, tag)
);

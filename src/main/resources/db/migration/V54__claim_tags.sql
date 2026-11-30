-- A claim's tags: trimmed, lower-cased, repeats dropped, sorted and comma separated ("a,b"); null when none.
ALTER TABLE claim ADD COLUMN tags VARCHAR(2000);
-- Every tag ever used on a sheet (the sheet shows a due-total for each, even once no claim carries it).
CREATE TABLE sheet_tag (
    sheet_id VARCHAR(200) NOT NULL REFERENCES sheet (id),
    tag VARCHAR(2000) NOT NULL,
    PRIMARY KEY (sheet_id, tag)
);

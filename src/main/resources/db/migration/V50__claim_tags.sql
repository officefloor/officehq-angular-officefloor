-- A claim may carry tags: trimmed, lower-cased, repeats dropped, kept sorted and comma separated (null for none).
ALTER TABLE claim ADD COLUMN tags VARCHAR(2000);
ALTER TABLE claim_history ADD COLUMN tags VARCHAR(2000);
-- Every tag ever used on a sheet: it keeps its due-total on the sheet even once no claim carries it.
CREATE TABLE sheet_tag (
    sheet_id VARCHAR(200) NOT NULL,
    tag_name VARCHAR(2000) NOT NULL,
    PRIMARY KEY (sheet_id, tag_name)
);

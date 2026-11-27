-- A claim's tags: lower-cased, trimmed, without repeats, sorted and comma separated (NULL = none).
ALTER TABLE claim ADD COLUMN tags VARCHAR(2000);
ALTER TABLE ASOF.claim ADD COLUMN tags VARCHAR(2000);
-- Every tag ever used on a sheet's claims: the sheet shows a due-total for each.
CREATE TABLE sheet_tag (
    sheet_id VARCHAR(200) NOT NULL REFERENCES sheet (id),
    tag      VARCHAR(200) NOT NULL,
    PRIMARY KEY (sheet_id, tag)
);
CREATE TABLE ASOF.sheet_tag (
    sheet_id VARCHAR(400) NOT NULL,
    tag      VARCHAR(200) NOT NULL
);
CREATE INDEX "ASOF_SHEET_TAG_SHEET" ON ASOF.sheet_tag (sheet_id);

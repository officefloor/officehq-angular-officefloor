-- A claim's tags: trimmed, lower-cased, without repeats, sorted and joined by commas; null for none.
ALTER TABLE claim ADD COLUMN tags VARCHAR(2000);
-- Every tag ever used on a sheet (a tag stays listed after the last claim carrying it drops it).
CREATE TABLE sheet_tag (
    sheet_id VARCHAR(200) NOT NULL REFERENCES sheet (id),
    tag VARCHAR(200) NOT NULL,
    CONSTRAINT sheet_tag_unique UNIQUE (sheet_id, tag)
);

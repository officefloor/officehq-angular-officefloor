-- A claim may carry tags: lower-cased, trimmed, no repeats, stored sorted and comma separated. Null: none.
ALTER TABLE claim ADD COLUMN tags VARCHAR(2000);

-- Every tag ever used on a sheet: kept even when no claim carries it any more.
CREATE TABLE claim_tag_used (
    sheet_id  VARCHAR(200)  NOT NULL,
    tag       VARCHAR(2000) NOT NULL,
    PRIMARY KEY (sheet_id, tag)
);

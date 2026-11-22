-- The claim's tags: trimmed, lower-cased, repeats dropped, sorted and comma separated ("a,b"); null when it has none.
ALTER TABLE claim ADD COLUMN tags VARCHAR(2000);
-- Every tag ever used on a claim of the sheet (kept when no claim carries it any more).
CREATE TABLE sheet_tag (
  sheet_id VARCHAR(200)  NOT NULL REFERENCES sheet(id) ON DELETE CASCADE,
  tag      VARCHAR(250)  NOT NULL,
  PRIMARY KEY (sheet_id, tag)
);

-- The sheet's claim templates: a name (trimmed, unique on the sheet), an amount and a note. Saving a
-- name again replaces its amount and note; claims made from a template copy them and keep no link.
CREATE TABLE claim_template (
  id        BIGINT AUTO_INCREMENT PRIMARY KEY,
  sheet_id  VARCHAR(200) NOT NULL REFERENCES sheet (id),
  name      VARCHAR(200) NOT NULL,
  cents     BIGINT       NOT NULL,
  note      VARCHAR(1000) NOT NULL,
  saved_by  VARCHAR(200) NOT NULL,
  UNIQUE (sheet_id, name)
);

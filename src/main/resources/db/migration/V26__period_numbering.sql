-- Period numbering: from period_numbering_from (NULL: off), a claim opened on a sheet whose today is
-- on or after it is numbered within its period, "<period>-<n>", or "X-<n>" when in no period. So a
-- claim's number (and the number a correction names) becomes text; sheet-wide numbers stay "1", "2", ...
ALTER TABLE sheet ADD COLUMN period_numbering_from DATE;
ALTER TABLE claim ALTER COLUMN number SET DATA TYPE VARCHAR(250);
ALTER TABLE claim ALTER COLUMN corrects_number SET DATA TYPE VARCHAR(250);
-- The last number given in each per-period sequence of a sheet ("P:<period>", or "" for claims in no period).
CREATE TABLE claim_number_seq (
  sheet_id  VARCHAR(200) NOT NULL REFERENCES sheet (id),
  seq_key   VARCHAR(210) NOT NULL,
  last_n    BIGINT       NOT NULL,
  PRIMARY KEY (sheet_id, seq_key)
);

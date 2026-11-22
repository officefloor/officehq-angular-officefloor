-- Period numbering: a claim's number may now be <period name>-<n> (or X-<n> for a claim in no
-- period) as well as a sheet-wide 1, 2, ...; so the number, and the number a correction corrects,
-- become text (existing numbers keep their digits).
ALTER TABLE claim ALTER COLUMN claim_number SET DATA TYPE VARCHAR(250);
ALTER TABLE claim ALTER COLUMN corrects SET DATA TYPE VARCHAR(250);
-- The last number handed out in each per-period sequence of a sheet: seq_key is 'P:<period name>'
-- for a period, 'X' for claims in no period. Never reused.
CREATE TABLE claim_sequence (
  sheet_id    VARCHAR(200) NOT NULL REFERENCES sheet(id) ON DELETE CASCADE,
  seq_key     VARCHAR(250) NOT NULL,
  last_number BIGINT NOT NULL,
  PRIMARY KEY (sheet_id, seq_key)
);

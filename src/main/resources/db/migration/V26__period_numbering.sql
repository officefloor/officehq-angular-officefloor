-- Period numbering: from period_numbering_from (NULL: off), while the sheet's today is on or after it, a claim
-- opened is numbered within its period, <period name>-<n>, or X-<n> when its date is in no period. A claim's
-- number (and the number a correction names) is therefore text; sheet-wide numbers stay as they were.
ALTER TABLE sheet ADD COLUMN period_numbering_from DATE;
ALTER TABLE claim ALTER COLUMN number VARCHAR(220);
ALTER TABLE claim ALTER COLUMN corrects VARCHAR(220);
-- The last number given in each per-period sequence of a sheet; seq_key is the period's name in lower case,
-- or '' for claims in no period.
CREATE TABLE claim_number_seq (
    sheet_id VARCHAR(200) NOT NULL REFERENCES sheet (id),
    seq_key VARCHAR(201) NOT NULL,
    last_number INT NOT NULL,
    CONSTRAINT claim_number_seq_key UNIQUE (sheet_id, seq_key)
);

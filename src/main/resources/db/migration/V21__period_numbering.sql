-- Period numbering: a claim opened while the sheet's period-numbering-from setting is on (and the
-- sheet's today is on or after it) is numbered within its period, <period name>-<n>, or X-<n> when it
-- lies in no period. A claim's number (and the number a correction names) is therefore text; the
-- sheet-wide numbers stay as they were ("1", "2", ...).
DROP INDEX claim_sheet_number;
ALTER TABLE claim ALTER COLUMN number SET DATA TYPE VARCHAR(250);
ALTER TABLE claim ALTER COLUMN corrects SET DATA TYPE VARCHAR(250);
CREATE UNIQUE INDEX claim_sheet_number ON claim (sheet_id, number);
-- The last number handed out in each period sequence of a sheet (key: the period's name; X: no period).
CREATE TABLE claim_number_seq (
    sheet_id VARCHAR(200) NOT NULL,
    seq_key VARCHAR(200) NOT NULL,
    last_number BIGINT NOT NULL,
    PRIMARY KEY (sheet_id, seq_key)
);

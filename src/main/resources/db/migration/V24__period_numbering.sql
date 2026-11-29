-- Period numbering: while the sheet's period-numbering-from setting is a date on or before the
-- sheet's today, an opened claim is numbered within its period (<period name>-<n>, from 1 in each
-- period) or, in no period, X-<n> in its own sequence. A claim's number (and the number a correction
-- names) is therefore text; claims numbered before keep their sheet-wide numbers.
ALTER TABLE claim ALTER COLUMN claim_number SET DATA TYPE VARCHAR(230);
ALTER TABLE claim ALTER COLUMN corrects SET DATA TYPE VARCHAR(230);
-- The last number given in each per-period sequence of a sheet: seq_key is 'p<period id>' for a
-- period, 'x' for claims in no period. Taken under the sheet row's lock, like the sheet-wide number.
CREATE TABLE claim_number_seq (
    sheet_id    VARCHAR(200) NOT NULL REFERENCES sheet (id),
    seq_key     VARCHAR(50)  NOT NULL,
    last_number INT          NOT NULL,
    PRIMARY KEY (sheet_id, seq_key)
);

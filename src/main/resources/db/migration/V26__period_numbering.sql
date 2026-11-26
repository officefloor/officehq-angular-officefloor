-- Period numbering: from this date (NULL = off), a claim opened takes a number within its period
-- (<period>-<n>), or X-<n> when its date is in no period. Claim numbers (and the number a correction
-- names) become text; earlier sheet-wide numbers keep their digits.
ALTER TABLE sheet ADD COLUMN period_numbering_from DATE;
ALTER TABLE claim ALTER COLUMN number SET DATA TYPE VARCHAR(200);
ALTER TABLE claim ALTER COLUMN corrects SET DATA TYPE VARCHAR(200);

-- The last number given in each period sequence of a sheet: seq_key is 'P:<period name>' or 'X'.
CREATE TABLE claim_number_seq (
    sheet_id VARCHAR(255) NOT NULL,
    seq_key VARCHAR(300) NOT NULL,
    last_number BIGINT NOT NULL,
    PRIMARY KEY (sheet_id, seq_key)
);

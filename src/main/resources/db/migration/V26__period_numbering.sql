-- Period numbering: from this date (null: off), while the sheet's today is on or after it, a claim
-- opened is numbered within its period, <period name>-<n>, counting from 1 in each period; a claim in
-- no period is numbered X-<n> in its own sequence. Claims opened before keep their sheet-wide
-- numbers, which continue (last_claim_number) when the setting is cleared. A claim's number, and the
-- number a correction names, become text so either form is held.
ALTER TABLE sheet ADD COLUMN period_numbering_from DATE;
ALTER TABLE claim ALTER COLUMN claim_number VARCHAR(255);
ALTER TABLE claim ALTER COLUMN corrects VARCHAR(255);
-- The last number given in each period sequence of a sheet: seq_key is 'p<period id>' or 'none'.
CREATE TABLE period_claim_number (
    sheet_id VARCHAR(255) NOT NULL,
    seq_key VARCHAR(64) NOT NULL,
    last_number BIGINT NOT NULL,
    PRIMARY KEY (sheet_id, seq_key)
);

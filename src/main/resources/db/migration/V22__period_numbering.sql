-- Period numbering: a claim's number may now be a label within its period (<period name>-<n>, or
-- X-<n> for a claim in no period), so number (and corrects, which names a claim by number) become text.
-- Sheet-wide numbers stay as they were ("1", "2", ...), and sheet.claim_seq keeps counting them.
ALTER TABLE claim ALTER COLUMN number SET DATA TYPE VARCHAR(220);
ALTER TABLE claim ALTER COLUMN corrects SET DATA TYPE VARCHAR(220);
-- The last number given in each period's own sequence (seq_key: 'P:' || period name, or 'X' for no period).
CREATE TABLE claim_period_seq (
    sheet_id VARCHAR(200) NOT NULL REFERENCES sheet (id) ON DELETE CASCADE,
    seq_key  VARCHAR(220) NOT NULL,
    last_n   BIGINT       NOT NULL,
    PRIMARY KEY (sheet_id, seq_key)
);

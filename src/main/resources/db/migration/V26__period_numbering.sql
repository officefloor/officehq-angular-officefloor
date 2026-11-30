-- Period numbering: while period_numbering_from is set and the sheet's today is on or after it, a
-- claim opened is numbered within the period its date falls in, "<period name>-<n>" counting from 1
-- in each period; a claim in no period is numbered "X-<n>" in a sequence of its own. Claims opened
-- before keep their sheet-wide numbers, and the sheet-wide sequence (sheet.last_claim_number) carries
-- on when the setting is cleared. A claim's number, and the number a correction corrects, are text.
ALTER TABLE sheet ADD COLUMN period_numbering_from DATE;
ALTER TABLE claim ALTER COLUMN claim_number SET DATA TYPE VARCHAR(220);
ALTER TABLE claim ALTER COLUMN corrects SET DATA TYPE VARCHAR(220);
-- The last number given out in each period sequence of a sheet: seq_key is "p:" and the period's
-- name in lower case, or "x" for claims in no period.
CREATE TABLE claim_sequence (
    sheet_id VARCHAR(200) NOT NULL REFERENCES sheet (id),
    seq_key VARCHAR(510) NOT NULL,
    last_number INT NOT NULL,
    PRIMARY KEY (sheet_id, seq_key)
);

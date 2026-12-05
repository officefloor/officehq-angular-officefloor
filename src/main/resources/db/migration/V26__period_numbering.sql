-- Period numbering: from period_numbering_from (NULL: off) on the sheet's today, a claim opened is numbered
-- within the period its date falls in (<period name>-<n>), or X-<n> when it falls in none, each from 1.
-- A claim's shown number is now text (claim_label); claim_number stays the sheet-wide sequence's number
-- (NULL for a claim numbered within a period). A correction names the claim it corrects by that text.
ALTER TABLE sheet ADD COLUMN period_numbering_from DATE;
ALTER TABLE claim ADD COLUMN claim_label VARCHAR(600);
UPDATE claim SET claim_label = CAST(claim_number AS VARCHAR) WHERE claim_number IS NOT NULL;
ALTER TABLE claim ADD COLUMN corrects_label VARCHAR(600);
UPDATE claim SET corrects_label = CAST(corrects_number AS VARCHAR) WHERE corrects_number IS NOT NULL;
ALTER TABLE claim DROP COLUMN corrects_number;
-- The last number each per-period sequence gave out: seq_key is 'P<period id>', or 'X' for no period.
CREATE TABLE claim_number_sequence (
    sheet_id    VARCHAR(200) NOT NULL REFERENCES sheet (id),
    seq_key     VARCHAR(100) NOT NULL,
    last_number BIGINT       NOT NULL,
    PRIMARY KEY (sheet_id, seq_key)
);

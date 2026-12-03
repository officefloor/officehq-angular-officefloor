-- The void reasons of a sheet: trimmed, non-blank, each at most once; listed in the order added.
CREATE TABLE void_reason (
    sheet_id VARCHAR(200)  NOT NULL,
    reason   VARCHAR(2000) NOT NULL,
    seq      BIGINT        NOT NULL,
    PRIMARY KEY (sheet_id, reason)
);

-- The reason a claim was voided with (chosen from the sheet's list at the time); a claim voided without one has no row.
CREATE TABLE claim_void_reason (
    sheet_id VARCHAR(200)  NOT NULL,
    claim_id BIGINT        NOT NULL,
    reason   VARCHAR(2000) NOT NULL,
    PRIMARY KEY (sheet_id, claim_id)
);

-- The user whose open editor locks a claim for everyone else, until it is saved or cancelled or the sheet's today changes.
CREATE TABLE claim_lock (
    claim_id BIGINT PRIMARY KEY,
    sheet_id VARCHAR(200) NOT NULL,
    locked_by VARCHAR(200) NOT NULL
);

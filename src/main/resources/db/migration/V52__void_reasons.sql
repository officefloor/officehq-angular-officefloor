-- The sheet's list of void reasons: while it is not empty, voiding a claim needs one of them.
CREATE TABLE sheet_void_reason (
    sheet_id VARCHAR(200) NOT NULL REFERENCES sheet(id),
    reason VARCHAR(255) NOT NULL,
    PRIMARY KEY (sheet_id, reason)
);
-- The reason a claim was voided with; null when none was given.
ALTER TABLE claim ADD COLUMN void_reason VARCHAR(255);

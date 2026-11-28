-- A sheet's void reasons, in the order added (trimmed, no repeats). While a sheet has any, voiding a claim
-- needs one of them; the claim keeps the reason it was voided with (null: none).
CREATE TABLE void_reason (
    id       BIGINT AUTO_INCREMENT PRIMARY KEY,
    sheet_id VARCHAR(200) NOT NULL REFERENCES sheet (id) ON DELETE CASCADE,
    reason   VARCHAR(200) NOT NULL,
    CONSTRAINT void_reason_unique UNIQUE (sheet_id, reason)
);
ALTER TABLE claim ADD COLUMN void_reason VARCHAR(200);

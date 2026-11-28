-- A claim's lines, in the order added (seq): a label (trimmed, never empty), a whole quantity (at least 1)
-- and a unit amount (two decimals). A claim with lines has the sum of qty x unit as its amount.
CREATE TABLE claim_line (
    seq BIGINT AUTO_INCREMENT PRIMARY KEY,
    sheet_id VARCHAR(200) NOT NULL REFERENCES sheet (id) ON DELETE CASCADE,
    claim_id BIGINT NOT NULL REFERENCES claim (id) ON DELETE CASCADE,
    label VARCHAR(200) NOT NULL,
    qty INT NOT NULL,
    unit DECIMAL(14, 2) NOT NULL
);
CREATE INDEX claim_line_claim ON claim_line (sheet_id, claim_id, seq);

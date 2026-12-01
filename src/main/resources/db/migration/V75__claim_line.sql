-- A DRAFT claim's lines, in the order added (by id): a label, a whole quantity from 1 and a unit amount. A claim
-- with lines has for its amount the quantities times the unit amounts added up.
CREATE TABLE claim_line (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    sheet_id VARCHAR(200) NOT NULL REFERENCES sheet (id),
    claim_id BIGINT NOT NULL REFERENCES claim (id),
    label VARCHAR(500) NOT NULL,
    qty INT NOT NULL,
    unit DECIMAL(15, 2) NOT NULL
);
CREATE INDEX claim_line_sheet ON claim_line (sheet_id, claim_id, id);

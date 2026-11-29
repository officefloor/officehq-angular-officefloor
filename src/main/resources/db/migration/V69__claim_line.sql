-- The lines of a claim, in the order added (by id): a label, a whole quantity of at least 1 and a unit
-- amount with two decimals. A claim with lines has the amount of its quantities times unit amounts added up.
CREATE TABLE claim_line (
    id       BIGINT         AUTO_INCREMENT PRIMARY KEY,
    sheet_id VARCHAR(200)   NOT NULL REFERENCES sheet (id),
    claim_id BIGINT         NOT NULL REFERENCES claim (id),
    label    VARCHAR(200)   NOT NULL,
    qty      INT            NOT NULL,
    unit     DECIMAL(15, 2) NOT NULL
);
CREATE INDEX claim_line_claim ON claim_line (sheet_id, claim_id, id);

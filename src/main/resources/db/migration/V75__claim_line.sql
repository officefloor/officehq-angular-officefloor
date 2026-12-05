-- A DRAFT claim's lines: a label, a quantity (a whole number, at least 1) and a unit amount in cents, shown in the
-- order added. A claim with lines has as its amount the quantities times the unit amounts added up.
CREATE TABLE claim_line (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    claim_id   BIGINT NOT NULL,
    label      VARCHAR(200) NOT NULL,
    qty        INT NOT NULL,
    unit_cents BIGINT NOT NULL
);
CREATE INDEX claim_line_claim ON claim_line (claim_id, id);

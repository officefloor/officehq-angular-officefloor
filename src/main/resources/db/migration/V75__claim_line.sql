-- A DRAFT claim's lines, in the order added by id. Each keeps its label (trimmed, never blank), its
-- quantity (a whole number, at least 1) and its unit amount in cents. A claim with lines has the
-- total of quantity times unit amount as its amount.
CREATE TABLE claim_line (
  id          BIGINT AUTO_INCREMENT PRIMARY KEY,
  sheet_id    VARCHAR(200) NOT NULL REFERENCES sheet (id),
  claim_id    BIGINT       NOT NULL REFERENCES claim (id),
  label       VARCHAR(200) NOT NULL,
  qty         INT          NOT NULL,
  unit_cents  BIGINT       NOT NULL
);
CREATE INDEX claim_line_sheet ON claim_line (sheet_id, claim_id, id);

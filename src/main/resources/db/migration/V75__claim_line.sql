-- A draft claim's lines, in the order added: a label, a whole quantity (at least 1) and a unit amount. A claim
-- with lines has as its amount the quantities times the unit amounts added up.
CREATE TABLE claim_line (
    id        BIGINT AUTO_INCREMENT PRIMARY KEY,
    sheet_id  VARCHAR(200)   NOT NULL REFERENCES sheet (id),
    claim_id  BIGINT         NOT NULL REFERENCES claim (id),
    label     VARCHAR(200)   NOT NULL,
    qty       INT            NOT NULL,
    unit      DECIMAL(14, 2) NOT NULL
);
CREATE INDEX claim_line_claim ON claim_line (sheet_id, claim_id, id);
CREATE TABLE ASOF.claim_line (
    id        BIGINT,
    sheet_id  VARCHAR(400)   NOT NULL,
    claim_id  BIGINT         NOT NULL,
    label     VARCHAR(200)   NOT NULL,
    qty       INT            NOT NULL,
    unit      DECIMAL(14, 2) NOT NULL
);
CREATE INDEX "ASOF_CLAIM_LINE_SHEET" ON ASOF.claim_line (sheet_id);

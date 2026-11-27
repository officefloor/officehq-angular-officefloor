-- A claim's status log: one line per status it has had, in order, with who set it, the sheet's today when
-- it was set, and the claim's due as computed at that moment (null = none). Claims added before the log have
-- no lines.
CREATE TABLE claim_log (
    id        BIGINT AUTO_INCREMENT PRIMARY KEY,
    sheet_id  VARCHAR(200)  NOT NULL REFERENCES sheet (id),
    claim_id  BIGINT        NOT NULL REFERENCES claim (id),
    status    VARCHAR(20)   NOT NULL,
    user_name VARCHAR(200),
    log_date  DATE          NOT NULL,
    due       DECIMAL(14,2)
);
CREATE INDEX claim_log_claim ON claim_log (sheet_id, claim_id, id);

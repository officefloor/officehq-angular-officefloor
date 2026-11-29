-- A claim's status log: one line per status it has had, oldest first (by id). Each line holds the
-- status, the signed-in user who made the change, the sheet's today when it was made, and the claim's
-- due as it was computed at that moment (two decimals; null for n/a). The DRAFT line is written when
-- the claim is added. Claims stored before the log began have no lines.
CREATE TABLE claim_log (
    id        BIGINT         AUTO_INCREMENT PRIMARY KEY,
    sheet_id  VARCHAR(200)   NOT NULL REFERENCES sheet (id),
    claim_id  BIGINT         NOT NULL REFERENCES claim (id),
    status    VARCHAR(10)    NOT NULL,
    logged_by VARCHAR(200)   NOT NULL,
    log_date  DATE           NOT NULL,
    due       DECIMAL(15, 2)
);
CREATE INDEX claim_log_claim ON claim_log (sheet_id, claim_id, id);

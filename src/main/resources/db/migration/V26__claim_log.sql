-- A claim's status log: one line per status it has had, oldest first (seq), with who made the change,
-- the sheet's today then and the claim's due as computed at that moment ("n/a" when it had no figure).
CREATE TABLE claim_log (
    seq BIGINT AUTO_INCREMENT PRIMARY KEY,
    sheet_id VARCHAR(200) NOT NULL REFERENCES sheet (id) ON DELETE CASCADE,
    claim_id BIGINT NOT NULL REFERENCES claim (id) ON DELETE CASCADE,
    status VARCHAR(20) NOT NULL,
    by_user VARCHAR(200) NOT NULL,
    on_date DATE NOT NULL,
    due VARCHAR(40) NOT NULL
);
CREATE INDEX claim_log_claim ON claim_log (sheet_id, claim_id, seq);

-- A claim's status log: one row per status it has had (DRAFT when added, then each move), with the user, the
-- sheet's today when the change was made and the claim's due as computed at that moment (n/a without a rate).
CREATE TABLE claim_log (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    sheet_id VARCHAR(200) NOT NULL REFERENCES sheet (id),
    claim_id BIGINT NOT NULL REFERENCES claim (id),
    status VARCHAR(10) NOT NULL,
    by_user VARCHAR(200) NOT NULL,
    log_date DATE NOT NULL,
    due VARCHAR(20) NOT NULL
);
CREATE INDEX claim_log_sheet ON claim_log (sheet_id, claim_id, id);

-- A claim's status log: one row per status it has had (DRAFT when added, then each change), oldest first,
-- with who made the change, the sheet's today then, and the claim's due as computed at that moment
-- (due_cents NULL for n/a).
CREATE TABLE claim_log (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    sheet_id VARCHAR(200) NOT NULL,
    claim_id BIGINT NOT NULL,
    status VARCHAR(20) NOT NULL,
    by_user VARCHAR(200) NOT NULL,
    on_date DATE NOT NULL,
    due_cents BIGINT
);
CREATE INDEX claim_log_sheet ON claim_log (sheet_id, claim_id, id);

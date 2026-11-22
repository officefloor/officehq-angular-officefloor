-- A claim's status log: one row per status it has had, oldest first (by id). Each row keeps the
-- status, the user who made the change, the sheet's today when it was made and the claim's due as
-- computed at that moment (NULL: n/a). The DRAFT row is written when the claim is added.
CREATE TABLE claim_log (
  id        BIGINT AUTO_INCREMENT PRIMARY KEY,
  claim_id  BIGINT        NOT NULL REFERENCES claim(id) ON DELETE CASCADE,
  status    VARCHAR(20)   NOT NULL,
  by_user   VARCHAR(200)  NOT NULL,
  log_date  DATE          NOT NULL,
  due       DECIMAL(15, 2)
);
CREATE INDEX claim_log_claim ON claim_log(claim_id, id);

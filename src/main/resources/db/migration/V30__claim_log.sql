-- A claim's status log: one row per status it has had (the DRAFT row written when it was added,
-- then one per change), oldest first by id. Each row keeps who made the change, the sheet's today
-- then, and the claim's due as it was computed at that moment (two decimals, or 'n/a').
CREATE TABLE claim_log (
  id        BIGINT AUTO_INCREMENT PRIMARY KEY,
  sheet_id  VARCHAR(200) NOT NULL REFERENCES sheet (id),
  claim_id  BIGINT       NOT NULL REFERENCES claim (id),
  status    VARCHAR(10)  NOT NULL,
  by_user   VARCHAR(200) NOT NULL,
  on_date   DATE         NOT NULL,
  due       VARCHAR(30)  NOT NULL
);
CREATE INDEX claim_log_sheet ON claim_log (sheet_id, claim_id, id);

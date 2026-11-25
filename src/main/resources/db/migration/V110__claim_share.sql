-- The shares of a claim held by other people on the sheet, in the order added by id: the holder (never
-- the claim's own person, at most once per claim) and their share in hundredths of a percent (more than
-- 0, all of a claim's shares together at most 10000).
CREATE TABLE claim_share (
  id          BIGINT AUTO_INCREMENT PRIMARY KEY,
  sheet_id    VARCHAR(200) NOT NULL REFERENCES sheet (id),
  claim_id    BIGINT       NOT NULL REFERENCES claim (id),
  person_id   BIGINT       NOT NULL REFERENCES person (id),
  share_bp    BIGINT       NOT NULL
);
CREATE INDEX claim_share_sheet ON claim_share (sheet_id, claim_id, id);

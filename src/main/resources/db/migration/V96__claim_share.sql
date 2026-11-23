-- A claim's shares, in the order added: another person on the sheet holds a percent (two decimals, more than 0.00)
-- of its due. The shares of one claim add up to at most 100.00; the claim's own person never holds one.
CREATE TABLE claim_share (
  id        BIGINT AUTO_INCREMENT PRIMARY KEY,
  claim_id  BIGINT        NOT NULL REFERENCES claim(id) ON DELETE CASCADE,
  person_id BIGINT        NOT NULL REFERENCES person(id) ON DELETE CASCADE,
  share     DECIMAL(5, 2) NOT NULL CHECK (share > 0 AND share <= 100),
  UNIQUE (claim_id, person_id)
);
CREATE INDEX claim_share_claim ON claim_share(claim_id, id);

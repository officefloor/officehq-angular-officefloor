-- A claim's shares, in the order shared (seq): another person on the sheet holds a part of the claim's
-- due (share percent, two decimals, above 0.00; a claim's shares total at most 100.00). Each person
-- holds at most one share of a claim, and never of their own claim.
CREATE TABLE claim_share (
    seq       BIGINT AUTO_INCREMENT PRIMARY KEY,
    sheet_id  VARCHAR(200)  NOT NULL REFERENCES sheet (id) ON DELETE CASCADE,
    claim_id  BIGINT        NOT NULL REFERENCES claim (id) ON DELETE CASCADE,
    person_id BIGINT        NOT NULL REFERENCES person (id) ON DELETE CASCADE,
    share     DECIMAL(5, 2) NOT NULL CHECK (share > 0 AND share <= 100),
    UNIQUE (claim_id, person_id)
);
CREATE INDEX claim_share_claim ON claim_share (sheet_id, claim_id, seq);

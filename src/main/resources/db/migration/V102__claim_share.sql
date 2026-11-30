-- The people a claim is shared with, in the order added: each holds a share percent (two decimals, more
-- than 0, all of a claim's shares totalling at most 100) of the claim's due; the sheet's today it was shared.
CREATE TABLE claim_share (
    id        BIGINT        AUTO_INCREMENT PRIMARY KEY,
    sheet_id  VARCHAR(200)  NOT NULL REFERENCES sheet (id),
    claim_id  BIGINT        NOT NULL REFERENCES claim (id),
    person_id BIGINT        NOT NULL REFERENCES person (id),
    share     DECIMAL(5, 2) NOT NULL,
    shared_on DATE          NOT NULL
);
CREATE INDEX claim_share_claim ON claim_share (sheet_id, claim_id, id);

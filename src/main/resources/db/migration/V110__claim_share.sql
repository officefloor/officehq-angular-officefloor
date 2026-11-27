-- A claim's shares: another person on the sheet holding a share percent (two decimals, more than 0.00) of the
-- claim's due, at most once per claim, listed in the order shared (id). The shares of a claim total at most 100.00.
CREATE TABLE claim_share (
    id        BIGINT AUTO_INCREMENT PRIMARY KEY,
    sheet_id  VARCHAR(200)  NOT NULL REFERENCES sheet (id),
    claim_id  BIGINT        NOT NULL,
    person_id BIGINT        NOT NULL,
    share     DECIMAL(5, 2) NOT NULL,
    UNIQUE (sheet_id, claim_id, person_id)
);
CREATE INDEX claim_share_sheet ON claim_share (sheet_id, claim_id, id);
CREATE TABLE ASOF.claim_share (
    id        BIGINT,
    sheet_id  VARCHAR(400)  NOT NULL,
    claim_id  BIGINT        NOT NULL,
    person_id BIGINT        NOT NULL,
    share     DECIMAL(5, 2) NOT NULL
);
CREATE INDEX "ASOF_CLAIM_SHARE_SHEET" ON ASOF.claim_share (sheet_id);

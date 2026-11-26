-- A claim's shares: another person of the sheet holding a share percent (two decimals, 0.01 to 100.00) of the
-- claim's due, at most once per claim, listed in the order they were added. The shares of a claim total at most
-- 100.00.
CREATE TABLE claim_share (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    sheet_id VARCHAR(200) NOT NULL REFERENCES sheet (id),
    claim_id BIGINT NOT NULL,
    person_id BIGINT NOT NULL,
    share DECIMAL(5, 2) NOT NULL,
    CONSTRAINT claim_share_unique UNIQUE (claim_id, person_id)
);

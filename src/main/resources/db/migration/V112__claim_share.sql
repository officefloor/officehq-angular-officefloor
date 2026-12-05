-- A claim shared with other people on the sheet: each holder with their share of the claim's due, in hundredths of
-- a percent (more than 0; a claim's shares add up to at most 100.00), listed in the order they were added.
CREATE TABLE claim_share (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    sheet_id   VARCHAR(200) NOT NULL,
    claim_id   BIGINT NOT NULL,
    person_id  BIGINT NOT NULL,
    share_bp   BIGINT NOT NULL
);
CREATE INDEX claim_share_sheet ON claim_share (sheet_id, claim_id, id);

-- The comments on a claim, in the order written (by id). Each holds the signed-in user who wrote it,
-- the sheet's today when it was written, and its body text (trimmed, never empty).
CREATE TABLE claim_comment (
    id         BIGINT        AUTO_INCREMENT PRIMARY KEY,
    sheet_id   VARCHAR(200)  NOT NULL REFERENCES sheet (id),
    claim_id   BIGINT        NOT NULL REFERENCES claim (id),
    written_by VARCHAR(200)  NOT NULL,
    written_on DATE          NOT NULL,
    body       VARCHAR(2000) NOT NULL
);
CREATE INDEX claim_comment_claim ON claim_comment (sheet_id, claim_id, id);

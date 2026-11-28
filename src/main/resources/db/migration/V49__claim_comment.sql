-- A claim's comments, in the order written (seq): the text (trimmed, never empty), who wrote it and the
-- sheet's today when it was written.
CREATE TABLE claim_comment (
    seq BIGINT AUTO_INCREMENT PRIMARY KEY,
    sheet_id VARCHAR(200) NOT NULL REFERENCES sheet (id) ON DELETE CASCADE,
    claim_id BIGINT NOT NULL REFERENCES claim (id) ON DELETE CASCADE,
    by_user VARCHAR(200) NOT NULL,
    on_date DATE NOT NULL,
    text VARCHAR(2000) NOT NULL
);
CREATE INDEX claim_comment_claim ON claim_comment (sheet_id, claim_id, seq);

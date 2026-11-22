-- A claim's comments, oldest first (by id): each with the user who wrote it, the sheet's today when it was written
-- and its text (trimmed, never empty).
CREATE TABLE claim_comment (
  id           BIGINT AUTO_INCREMENT PRIMARY KEY,
  claim_id     BIGINT         NOT NULL REFERENCES claim(id) ON DELETE CASCADE,
  by_user      VARCHAR(200)   NOT NULL,
  comment_date DATE           NOT NULL,
  text         VARCHAR(4000)  NOT NULL
);
CREATE INDEX claim_comment_claim ON claim_comment(claim_id, id);

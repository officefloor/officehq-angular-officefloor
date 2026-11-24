-- A claim's comments, oldest first by id. Each keeps who wrote it, the sheet's today when it was
-- written, and its text (trimmed, never blank).
CREATE TABLE claim_comment (
  id        BIGINT AUTO_INCREMENT PRIMARY KEY,
  sheet_id  VARCHAR(200)  NOT NULL REFERENCES sheet (id),
  claim_id  BIGINT        NOT NULL REFERENCES claim (id),
  by_user   VARCHAR(200)  NOT NULL,
  on_date   DATE          NOT NULL,
  body      VARCHAR(2000) NOT NULL
);
CREATE INDEX claim_comment_sheet ON claim_comment (sheet_id, claim_id, id);

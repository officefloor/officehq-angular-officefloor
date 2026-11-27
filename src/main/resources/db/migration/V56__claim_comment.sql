-- A claim's comments, in the order written: the text, the user who wrote it and the sheet's today then.
CREATE TABLE claim_comment (
    id           BIGINT AUTO_INCREMENT PRIMARY KEY,
    sheet_id     VARCHAR(200)  NOT NULL REFERENCES sheet (id),
    claim_id     BIGINT        NOT NULL REFERENCES claim (id),
    user_name    VARCHAR(200),
    comment_date DATE          NOT NULL,
    text         VARCHAR(2000) NOT NULL
);
CREATE INDEX claim_comment_claim ON claim_comment (sheet_id, claim_id, id);
CREATE TABLE ASOF.claim_comment (
    id           BIGINT,
    sheet_id     VARCHAR(400)  NOT NULL,
    claim_id     BIGINT        NOT NULL,
    user_name    VARCHAR(200),
    comment_date DATE          NOT NULL,
    text         VARCHAR(2000) NOT NULL
);
CREATE INDEX "ASOF_CLAIM_COMMENT_SHEET" ON ASOF.claim_comment (sheet_id);

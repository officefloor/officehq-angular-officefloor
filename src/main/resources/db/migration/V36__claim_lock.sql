-- Who holds a claim's editor open: opening a claim's editor locks it for other users until the editor is
-- saved or cancelled, or the sheet's today changes. At most one lock per claim.
CREATE TABLE claim_lock (
    sheet_id   VARCHAR(200)  NOT NULL,
    claim_id   BIGINT        NOT NULL,
    person_id  BIGINT        NOT NULL,
    user_name  VARCHAR(200)  NOT NULL,
    CONSTRAINT claim_lock_pk PRIMARY KEY (sheet_id, claim_id)
);
CREATE INDEX claim_lock_user ON claim_lock (sheet_id, user_name);

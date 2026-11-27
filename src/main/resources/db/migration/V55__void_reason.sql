-- The sheet's void reasons, in the order added: while the list is not empty, voiding a claim needs one of them.
-- A reason (trimmed) is on a sheet's list at most once.
CREATE TABLE sheet_void_reason (
    sheet_id VARCHAR(200) NOT NULL REFERENCES sheet (id),
    seq      BIGINT       NOT NULL,
    reason   VARCHAR(200) NOT NULL,
    PRIMARY KEY (sheet_id, reason)
);
CREATE TABLE ASOF.sheet_void_reason (
    sheet_id VARCHAR(400) NOT NULL,
    seq      BIGINT       NOT NULL,
    reason   VARCHAR(200) NOT NULL
);
CREATE INDEX "ASOF_SHEET_VOID_REASON_SHEET" ON ASOF.sheet_void_reason (sheet_id);
-- The reason a claim was voided with (NULL = none given).
ALTER TABLE claim ADD COLUMN void_reason VARCHAR(200);
ALTER TABLE ASOF.claim ADD COLUMN void_reason VARCHAR(200);

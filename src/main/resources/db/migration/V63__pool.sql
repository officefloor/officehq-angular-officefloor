-- The sheet's pools: a name (trimmed, unique on the sheet), listed in the order added (seq).
CREATE TABLE pool (
    sheet_id VARCHAR(200) NOT NULL REFERENCES sheet (id),
    seq      BIGINT       NOT NULL,
    name     VARCHAR(200) NOT NULL,
    PRIMARY KEY (sheet_id, name)
);
-- A pool's members: a person on the sheet, at most once per pool, with a share percent (two decimals, more than
-- 0.00 and at most 100.00), listed in the order added (seq). A person can be in several pools.
CREATE TABLE pool_member (
    sheet_id  VARCHAR(200)  NOT NULL REFERENCES sheet (id),
    pool_name VARCHAR(200)  NOT NULL,
    person_id BIGINT        NOT NULL,
    seq       BIGINT        NOT NULL,
    share     DECIMAL(5, 2) NOT NULL,
    PRIMARY KEY (sheet_id, pool_name, person_id)
);
CREATE TABLE ASOF.pool (
    sheet_id VARCHAR(400) NOT NULL,
    seq      BIGINT       NOT NULL,
    name     VARCHAR(200) NOT NULL
);
CREATE INDEX "ASOF_POOL_SHEET" ON ASOF.pool (sheet_id);
CREATE TABLE ASOF.pool_member (
    sheet_id  VARCHAR(400)  NOT NULL,
    pool_name VARCHAR(200)  NOT NULL,
    person_id BIGINT        NOT NULL,
    seq       BIGINT        NOT NULL,
    share     DECIMAL(5, 2) NOT NULL
);
CREATE INDEX "ASOF_POOL_MEMBER_SHEET" ON ASOF.pool_member (sheet_id);

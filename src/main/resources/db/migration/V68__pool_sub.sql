-- A pool's pool members: another pool on the sheet (child_name) with a share percent (two decimals, more than 0.00
-- and at most 100.00). A pool is a member of at most one pool, never contains itself through any chain, and a chain
-- of pools is at most three deep. seq is shared with pool_member so a pool's members list in the order added.
CREATE TABLE pool_sub (
    sheet_id   VARCHAR(200)  NOT NULL REFERENCES sheet (id),
    pool_name  VARCHAR(200)  NOT NULL,
    child_name VARCHAR(200)  NOT NULL,
    seq        BIGINT        NOT NULL,
    share      DECIMAL(5, 2) NOT NULL,
    PRIMARY KEY (sheet_id, child_name)
);
CREATE TABLE ASOF.pool_sub (
    sheet_id   VARCHAR(400)  NOT NULL,
    pool_name  VARCHAR(200)  NOT NULL,
    child_name VARCHAR(200)  NOT NULL,
    seq        BIGINT        NOT NULL,
    share      DECIMAL(5, 2) NOT NULL
);
CREATE INDEX "ASOF_POOL_SUB_SHEET" ON ASOF.pool_sub (sheet_id);

-- A pool's pool members: another pool of the sheet with a share percent (more than 0, at most 100), listed with
-- the pool's person members by seq (one sequence across pool_member and pool_sub). A pool is a member of at most
-- one pool, never contains itself through any chain, and a chain of pools is at most three deep.
CREATE TABLE pool_sub (
    sheet_id    VARCHAR(200)  NOT NULL,
    pool        VARCHAR(200)  NOT NULL,
    member_pool VARCHAR(200)  NOT NULL,
    share       DECIMAL(5, 2) NOT NULL,
    seq         BIGINT        NOT NULL,
    PRIMARY KEY (sheet_id, member_pool)
);

-- A sheet's pools: a name (trimmed, unique on the sheet), in the order added.
CREATE TABLE pool (
    id       BIGINT AUTO_INCREMENT PRIMARY KEY,
    sheet_id VARCHAR(200) NOT NULL REFERENCES sheet (id) ON DELETE CASCADE,
    name     VARCHAR(200) NOT NULL,
    CONSTRAINT pool_unique UNIQUE (sheet_id, name)
);
-- A pool's members: a person on the sheet (at most once per pool) and their share percent (two decimals,
-- more than 0.00 and at most 100.00). A retired member's share counts as 0.00 toward the pool's total.
CREATE TABLE pool_member (
    id        BIGINT AUTO_INCREMENT PRIMARY KEY,
    sheet_id  VARCHAR(200)  NOT NULL REFERENCES sheet (id) ON DELETE CASCADE,
    pool_id   BIGINT        NOT NULL REFERENCES pool (id) ON DELETE CASCADE,
    person_id BIGINT        NOT NULL,
    share     DECIMAL(5, 2) NOT NULL,
    CONSTRAINT pool_member_unique UNIQUE (pool_id, person_id)
);

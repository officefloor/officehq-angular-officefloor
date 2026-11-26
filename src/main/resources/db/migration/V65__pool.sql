-- A sheet's pools: trimmed, non-blank names, each at most once per sheet, listed in the order they were added.
CREATE TABLE pool (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    sheet_id VARCHAR(200) NOT NULL REFERENCES sheet (id),
    name VARCHAR(200) NOT NULL,
    CONSTRAINT pool_unique UNIQUE (sheet_id, name)
);
-- A pool's members: a person of the sheet, at most once per pool, with a share percent (two decimals, 0.01 to 100.00).
CREATE TABLE pool_member (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    sheet_id VARCHAR(200) NOT NULL REFERENCES sheet (id),
    pool_id BIGINT NOT NULL REFERENCES pool (id),
    person_id BIGINT NOT NULL REFERENCES person (id),
    share DECIMAL(5, 2) NOT NULL,
    CONSTRAINT pool_member_unique UNIQUE (pool_id, person_id)
);

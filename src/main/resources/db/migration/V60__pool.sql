-- The sheet's pools: a name (trimmed, unique on the sheet), kept in the order they were added.
CREATE TABLE sheet_pool (
    sheet_id VARCHAR(200) NOT NULL REFERENCES sheet(id),
    name VARCHAR(255) NOT NULL,
    seq INT NOT NULL,
    PRIMARY KEY (sheet_id, name)
);
-- A pool's members: a person on the sheet (at most once per pool) with a share percent (two decimals,
-- more than 0.00 and at most 100.00), kept in the order they were added. A person can be in several pools.
CREATE TABLE sheet_pool_member (
    sheet_id VARCHAR(200) NOT NULL REFERENCES sheet(id),
    pool_name VARCHAR(255) NOT NULL,
    person_id BIGINT NOT NULL REFERENCES person(id),
    share NUMERIC(5, 2) NOT NULL,
    seq INT NOT NULL,
    PRIMARY KEY (sheet_id, pool_name, person_id)
);

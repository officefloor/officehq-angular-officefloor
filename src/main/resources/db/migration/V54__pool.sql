-- The pools of a sheet: trimmed, non-blank names, each at most once; listed in the order added.
CREATE TABLE pool (
    sheet_id VARCHAR(200) NOT NULL,
    name     VARCHAR(200) NOT NULL,
    seq      BIGINT       NOT NULL,
    PRIMARY KEY (sheet_id, name)
);

-- A pool's members: a person of the sheet, at most once per pool, with a share percent (more than 0, at most 100).
CREATE TABLE pool_member (
    sheet_id  VARCHAR(200)  NOT NULL,
    pool      VARCHAR(200)  NOT NULL,
    person_id BIGINT        NOT NULL,
    share     DECIMAL(5, 2) NOT NULL,
    seq       BIGINT        NOT NULL,
    PRIMARY KEY (sheet_id, pool, person_id)
);

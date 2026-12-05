-- The sheet's pools: each name at most once per sheet, listed in the order added. A pool's members are people on
-- the sheet, each at most once per pool, with a share in hundredths of a percent (1..10000).
CREATE TABLE pool (
    id       BIGINT AUTO_INCREMENT PRIMARY KEY,
    sheet_id VARCHAR(200) NOT NULL REFERENCES sheet (id),
    name     VARCHAR(200) NOT NULL,
    UNIQUE (sheet_id, name)
);
CREATE TABLE pool_member (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    pool_id     BIGINT NOT NULL REFERENCES pool (id),
    person_id   BIGINT NOT NULL REFERENCES person (id),
    share_cents INT    NOT NULL,
    UNIQUE (pool_id, person_id)
);

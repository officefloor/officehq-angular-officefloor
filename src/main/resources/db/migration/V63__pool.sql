-- The sheet's pools, in the order added. A pool's name (trimmed) is unique on its sheet.
CREATE TABLE pool (
  id        BIGINT AUTO_INCREMENT PRIMARY KEY,
  sheet_id  VARCHAR(200) NOT NULL REFERENCES sheet (id),
  name      VARCHAR(200) NOT NULL,
  added_by  VARCHAR(200) NOT NULL,
  UNIQUE (sheet_id, name)
);
-- A pool's members: each a person of the sheet, at most once per pool, with a share percent
-- (more than 0.00, at most 100.00). A person can be in several pools.
CREATE TABLE pool_member (
  id         BIGINT AUTO_INCREMENT PRIMARY KEY,
  pool_id    BIGINT        NOT NULL REFERENCES pool (id),
  person_id  BIGINT        NOT NULL REFERENCES person (id),
  share      DECIMAL(5, 2) NOT NULL,
  added_by   VARCHAR(200)  NOT NULL,
  UNIQUE (pool_id, person_id)
);

-- A sheet's pools: a name (trimmed, unique on the sheet), listed in the order added.
CREATE TABLE pool (
  sheet_id VARCHAR(200) NOT NULL REFERENCES sheet(id) ON DELETE CASCADE,
  name     VARCHAR(200) NOT NULL,
  position INT          NOT NULL,
  PRIMARY KEY (sheet_id, name)
);
-- A pool's members: a person of the sheet with a share percent (more than 0.00, at most 100.00), listed in
-- the order added. A person is in a pool at most once, and may be in several pools. A retired member's share
-- counts as 0.00 toward the pool's total.
CREATE TABLE pool_member (
  sheet_id  VARCHAR(200) NOT NULL,
  pool_name VARCHAR(200) NOT NULL,
  person_id BIGINT       NOT NULL REFERENCES person(id) ON DELETE CASCADE,
  share     DECIMAL(5, 2) NOT NULL CHECK (share > 0 AND share <= 100),
  position  INT          NOT NULL,
  PRIMARY KEY (sheet_id, pool_name, person_id),
  FOREIGN KEY (sheet_id, pool_name) REFERENCES pool(sheet_id, name) ON DELETE CASCADE
);

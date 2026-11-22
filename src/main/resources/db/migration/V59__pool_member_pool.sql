-- A pool's pool members: another pool of the sheet with a share percent, listed with the pool's person members in
-- the order added (position shared with pool_member). A pool is a member of at most one pool, never contains itself
-- through any chain, and a chain of pools is at most three deep. A pool member of another has no pot of its own:
-- its pot is its cut in the pool above.
CREATE TABLE pool_member_pool (
  sheet_id    VARCHAR(200)  NOT NULL,
  pool_name   VARCHAR(200)  NOT NULL,
  member_pool VARCHAR(200)  NOT NULL,
  share       DECIMAL(5, 2) NOT NULL CHECK (share > 0 AND share <= 100),
  position    INT           NOT NULL,
  PRIMARY KEY (sheet_id, member_pool),
  FOREIGN KEY (sheet_id, pool_name) REFERENCES pool(sheet_id, name) ON DELETE CASCADE,
  FOREIGN KEY (sheet_id, member_pool) REFERENCES pool(sheet_id, name) ON DELETE CASCADE
);

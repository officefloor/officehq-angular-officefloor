-- Closing (or soft-closing) a period also fixes every pool member's cut for it as it stood at that moment, by pool
-- and member key (a person's id, or pool-<name> for a member pool). Reopening removes the rows: the cuts are live again.
CREATE TABLE period_pool_cut (
  sheet_id    VARCHAR(200) NOT NULL,
  period_name VARCHAR(100) NOT NULL,
  pool_name   VARCHAR(200) NOT NULL,
  member_key  VARCHAR(220) NOT NULL,
  position    INT NOT NULL,
  cut         DECIMAL(15, 2) NOT NULL,
  PRIMARY KEY (sheet_id, period_name, pool_name, member_key),
  FOREIGN KEY (sheet_id, period_name) REFERENCES period(sheet_id, name) ON DELETE CASCADE
);

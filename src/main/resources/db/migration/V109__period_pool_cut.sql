-- Each pool member's cut for a closed or soft-closed period, fixed when the period was closed (as the
-- pools stood at that moment): by pool name and member key (the person's id, or pool-<name> for a
-- member pool), two decimals, blank when the member had no cut. Dropped when the period is reopened.
CREATE TABLE period_pool_cut (
  period_id  BIGINT NOT NULL REFERENCES period (id),
  pool_name  VARCHAR(400) NOT NULL,
  member_key VARCHAR(420) NOT NULL,
  cut        VARCHAR(40) NOT NULL,
  PRIMARY KEY (period_id, pool_name, member_key)
);

-- Each pool member's cut for a closed (or soft-closed) period, fixed as it stood when the period was
-- closed (blank when the member had no cut then), with the sheet's today of the close. The member is
-- "person:<id>" or "pool:<id>". Dropped when the period is reopened, so the cuts are live again.
CREATE TABLE period_pool_cut (
    period_id  BIGINT        NOT NULL REFERENCES period (id),
    pool_id    BIGINT        NOT NULL,
    member_key VARCHAR(60)   NOT NULL,
    cut        VARCHAR(30)   DEFAULT '' NOT NULL,
    made_on    DATE          NOT NULL,
    PRIMARY KEY (period_id, pool_id, member_key)
);

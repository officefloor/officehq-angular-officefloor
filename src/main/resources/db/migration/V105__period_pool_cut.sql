-- Each pool member's cut for a closed (or soft-closed) period, fixed at the moment it was closed (one
-- row per member of every pool shown then). The key is the pool's name, a newline, then the member's
-- key (the person's id, or "pool-<name>" for a pool as the member); the cut is two decimals, or ""
-- when the member had none then. Reopening the period deletes its rows: the cuts are live again.
CREATE TABLE period_pool_cut (
    period_id BIGINT NOT NULL REFERENCES period(id),
    cut_key VARCHAR(600) NOT NULL,
    cut VARCHAR(40) NOT NULL,
    PRIMARY KEY (period_id, cut_key)
);

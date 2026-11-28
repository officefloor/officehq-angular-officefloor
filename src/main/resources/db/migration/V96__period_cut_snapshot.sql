-- Each pool member's cut for a closed or soft-closed period, fixed when it was closed: what the cuts
-- depend on (the pot, the pools and their members, the people with their retirement and holds) as
-- they stood at that moment, as JSON. Removed on reopen, when the period's cuts are live again.
CREATE TABLE period_cut_snapshot (
    sheet_id    VARCHAR(200)     NOT NULL,
    period_name VARCHAR(200)     NOT NULL,
    snapshot    VARCHAR(1000000) NOT NULL,
    PRIMARY KEY (sheet_id, period_name),
    FOREIGN KEY (sheet_id, period_name) REFERENCES period (sheet_id, name) ON DELETE CASCADE
);

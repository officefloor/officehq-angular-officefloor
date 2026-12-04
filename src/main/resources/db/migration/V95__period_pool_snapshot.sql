-- Closing (or soft-closing) a period fixes the pools as they stood at that moment: the pools and their
-- members, the pot, each person's retirement and holds, and the sheet's today then (JSON, the shape of
-- the pool history). The per-period cut shows the cuts worked out from it. Reopening removes it.
CREATE TABLE period_pool_snapshot (
    sheet_id    VARCHAR(200)     NOT NULL,
    period_name VARCHAR(200)     NOT NULL,
    snapshot    VARCHAR(1000000) NOT NULL,
    PRIMARY KEY (sheet_id, period_name)
);

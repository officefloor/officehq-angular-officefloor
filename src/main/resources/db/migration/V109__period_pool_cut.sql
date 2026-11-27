-- When a period is closed or soft-closed, every pool member's cut is fixed as it stood at that moment (cut NULL = the
-- member had none). cuts_fixed marks a period whose cuts were fixed (a period closed before this existed keeps its
-- live per-period cuts). Reopening the period removes its rows and clears the mark, so the cuts are live again.
ALTER TABLE period ADD COLUMN cuts_fixed BOOLEAN DEFAULT FALSE NOT NULL;
ALTER TABLE ASOF.period ADD COLUMN cuts_fixed BOOLEAN DEFAULT FALSE NOT NULL;
CREATE TABLE period_pool_cut (
    sheet_id    VARCHAR(200)  NOT NULL REFERENCES sheet (id),
    period_name VARCHAR(500)  NOT NULL,
    pool_name   VARCHAR(500)  NOT NULL,
    member_key  VARCHAR(600)  NOT NULL,
    cut         DECIMAL(14,2)
);
CREATE INDEX period_pool_cut_sheet ON period_pool_cut (sheet_id);
CREATE TABLE ASOF.period_pool_cut (
    sheet_id    VARCHAR(400)  NOT NULL,
    period_name VARCHAR(500)  NOT NULL,
    pool_name   VARCHAR(500)  NOT NULL,
    member_key  VARCHAR(600)  NOT NULL,
    cut         DECIMAL(14,2)
);
CREATE INDEX "ASOF_PERIOD_POOL_CUT_SHEET" ON ASOF.period_pool_cut (sheet_id);

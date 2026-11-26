-- Each pool member's cut fixed when a period was closed or soft-closed, as it stood at that moment: cut is NULL when
-- the member had no cut then. Removed when the period is reopened, so its cuts are live again.
CREATE TABLE period_pool_cut (
    sheet_id VARCHAR(200) NOT NULL,
    period_name VARCHAR(255) NOT NULL,
    pool_name VARCHAR(255) NOT NULL,
    member_key VARCHAR(255) NOT NULL,
    cut DECIMAL(19, 2)
);
CREATE INDEX period_pool_cut_sheet ON period_pool_cut (sheet_id, period_name);

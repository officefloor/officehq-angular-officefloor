-- The pools, people and pot as they stood the moment a period was closed or soft-closed (JSON), so each pool
-- member's cut for that period is fixed from then on; NULL while the period is open (reopening clears it).
ALTER TABLE period ADD COLUMN pool_cuts CLOB;

-- Sheet-wide numbering restarts each fiscal year: claims opened from now on are numbered FY<yyyy>-<n>,
-- counted in claim_period_seq under seq_key 'FY:' || yyyy (shared across a sheet's tree).
-- Numbers already given stay; sheet.claim_seq is kept but no longer advanced.
SELECT 1;

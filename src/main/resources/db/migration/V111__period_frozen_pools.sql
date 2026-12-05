-- Closing or soft-closing a period fixes every pool member's cut for it as it stood then: the pools, the pot, the
-- retired and held people and the sheet's today at that moment (serialized; NULL while open). Reopening clears it.
ALTER TABLE period ADD COLUMN frozen_pools VARBINARY(1000000);

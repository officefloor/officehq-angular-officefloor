-- A statement binds a claim's due as shown: stated_due now holds the claim's due when the statement
-- was taken, late charge and floor included, rather than the figure under its late charge. While a
-- claim is bound it shows and totals stated_due as it is, and its late charge no longer follows the
-- sheet's today; the next statement keeps it, and cancelling the statement unbinds it (live again).
-- Rows bound before this change keep the figure they were bound to (the store is in memory: none).
COMMENT ON COLUMN claim.stated_due IS 'The due, late charge and floor included, a statement bound the claim to; null when unbound or n/a';

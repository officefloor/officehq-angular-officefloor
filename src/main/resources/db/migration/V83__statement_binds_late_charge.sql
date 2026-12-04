-- A statement now binds a claim's due as shown, late charge and floor included: while bound the claim
-- shows and totals stated_due as it is (its late charge no longer follows the sheet's today), and the
-- next statement binds the figure as shown then (a bound one stays as it is). A settled claim's frozen
-- figure (settled_due) still wins. (Was: the figure under the late charge.)
COMMENT ON COLUMN claim.stated_due IS 'The due the last statement bound the claim to as shown then, late charge and floor included; null when it had none';

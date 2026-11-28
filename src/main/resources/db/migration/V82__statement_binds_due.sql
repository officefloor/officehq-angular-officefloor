-- A statement now binds each claim's due as shown, late charge and floor included: while bound, the
-- claim shows and totals stated_due as it is (its late charge no longer follows the sheet's today).
COMMENT ON COLUMN claim.stated_due IS 'The due a statement bound, late charge and floor included (null: n/a)';

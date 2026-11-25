-- Whether the figure a statement bound the claim to (stated_cents) is its whole due as shown, late
-- charge and floor included: while bound, such a claim shows and totals that figure as it is. A
-- claim bound before this (FALSE) keeps its bound rate figure, its late charge following the sheet's today.
ALTER TABLE claim ADD COLUMN stated_whole BOOLEAN DEFAULT FALSE NOT NULL;

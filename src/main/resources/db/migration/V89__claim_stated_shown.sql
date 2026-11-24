-- Whether a statement bound the claim to its due as shown (late charge and floor included), so the
-- bound figure is shown as it is; false for a binding of the rate figure alone (taken before this).
ALTER TABLE claim ADD COLUMN stated_shown BOOLEAN NOT NULL DEFAULT FALSE;

-- The floor is applied before the late charge again: a claim's live due is its rate figure held to at
-- least the floor, plus the late charge worked out on that floored figure. A statement binds that due.
-- Settled and already-stated figures stay as they were frozen.
COMMENT ON COLUMN claim.stated_due IS 'The due a statement bound: the floored figure plus its late charge (null: n/a)';

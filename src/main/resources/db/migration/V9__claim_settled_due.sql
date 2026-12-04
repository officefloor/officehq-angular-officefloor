-- The due a claim had when it was settled, in cents, kept so later rate changes do not alter it.
-- NULL while the claim is not settled, or when its person's grade had no rate at settling (then it stays live).
ALTER TABLE claim ADD COLUMN settled_due_cents BIGINT;

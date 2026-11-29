-- A deferral takes effect only once a statement's binding ends: while the claim is stated it counts in
-- the totals, can be overdue and can be settled; once unbound (its statement cancelled, or the next
-- statement leaves it unbound) and before deferred_until, it counts in no total (a claim settled while
-- bound included).
COMMENT ON COLUMN claim.deferred_until IS 'The date the claim is deferred until; in effect only while unbound (null: never deferred)';

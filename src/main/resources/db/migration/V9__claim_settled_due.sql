-- A settled claim's due, fixed when it was settled (its amount times its person's grade's rate then,
-- divided by 100, two decimals). Null for a claim that is not settled, or that was settled while its
-- grade had no rate; such a claim's due stays live.
ALTER TABLE claim ADD COLUMN settled_due DECIMAL(14, 2);

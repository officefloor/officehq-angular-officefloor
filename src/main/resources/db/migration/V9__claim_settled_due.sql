-- A settled claim's due, fixed at the moment of settling (amount times its person's grade's rate
-- then). NULL while not settled, or when the grade had no rate at settling (the due stays live).
ALTER TABLE claim ADD COLUMN settled_due DECIMAL(15, 2);

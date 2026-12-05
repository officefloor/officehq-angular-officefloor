-- The sheet's cap in cents: a person's due-total is at most it (NULL: no cap).
ALTER TABLE sheet ADD COLUMN cap_cents BIGINT CHECK (cap_cents >= 0);

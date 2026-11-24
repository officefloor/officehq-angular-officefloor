-- A sheet's cap in cents: a person's due-total is at most this. NULL means no cap.
ALTER TABLE sheet ADD COLUMN cap_cents BIGINT NULL CHECK (cap_cents IS NULL OR cap_cents >= 0);

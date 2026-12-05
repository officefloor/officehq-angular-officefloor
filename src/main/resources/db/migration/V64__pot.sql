-- The sheet's pot in cents (NULL: none, not dated): each member of a balanced pool shows their cut of it.
ALTER TABLE sheet ADD COLUMN pot_cents BIGINT;

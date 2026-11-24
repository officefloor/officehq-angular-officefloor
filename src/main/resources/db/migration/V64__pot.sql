-- The sheet's pot in cents (NULL: none; not dated): split among each balanced pool's members by share.
ALTER TABLE sheet ADD COLUMN pot BIGINT;

-- The classic due-total of a closed period: the due of its claims counted by their status when it was closed
-- (OPEN, SETTLED and PENDING count), fixed at closing; NULL while open.
ALTER TABLE period ADD COLUMN classic_total DECIMAL(19, 2);

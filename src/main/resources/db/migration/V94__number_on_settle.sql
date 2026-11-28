-- Claims are now numbered when they are settled (or approved), not when they are opened: an OPEN,
-- PENDING or REVIEW claim opened from now on has no number until settlement. Claims already numbered
-- keep their numbers, so no data changes.
SELECT 1;

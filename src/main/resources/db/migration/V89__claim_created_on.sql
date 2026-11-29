-- A claim keeps the day it was created (the sheet's today then): the terms that fix its due-by are those in
-- force on that day (the person's own, those of the grade they had that day, else the sheet's). Claims already
-- stored take the earliest day their history was kept on, else their date.
ALTER TABLE claim ADD COLUMN created_on DATE;
UPDATE claim c SET created_on = COALESCE(
    (SELECT MIN(h.made_on) FROM claim_history h WHERE h.claim_id = c.id AND h.made_on > DATE '0001-01-01'),
    c.claim_date);

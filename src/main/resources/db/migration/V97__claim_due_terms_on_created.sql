-- A claim's due-by is fixed when the claim is created with the terms in force on the day it is created (the
-- sheet's today then), not on the claim's date: the person's own terms, the terms of the grade the person held
-- that day and the sheet's terms are each looked up on that day. The due-by is still that many business days
-- after the claim's date. Claims already on a sheet keep the due-by (and due_terms) they were fixed with.
-- No column changes: due_terms records the terms so found.
SELECT 1;

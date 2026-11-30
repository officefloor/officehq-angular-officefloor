-- The sheet's today a person's flag or approver was set on (made_on): a view as of an earlier date does
-- not show it. Rows from before this column have none and show on every view.
ALTER TABLE person_flag ADD COLUMN made_on DATE;
ALTER TABLE person_approver ADD COLUMN made_on DATE;

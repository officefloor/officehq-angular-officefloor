-- Approver: a user name on a person (trimmed; NULL: none). That user may approve or reject the person's PENDING claims
-- as a steward may (the opener and the last editor still may not approve their own).
ALTER TABLE person ADD COLUMN approver VARCHAR(200);

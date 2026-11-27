-- A person's approver: a user name (NULL = none). That user may approve or reject the person's PENDING claims as
-- a steward may (the opener and the last editor still may not approve their own).
ALTER TABLE person ADD COLUMN approver VARCHAR(200);
ALTER TABLE ASOF.person ADD COLUMN approver VARCHAR(200);

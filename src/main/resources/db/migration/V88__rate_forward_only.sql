-- A rate saved with a from-date on or after the sheet's today is forward-only: it applies only to claims added after
-- it was saved. Rates set and claims added draw their place in time from one shared sequence: a claim whose
-- rate_seq is below a forward-only rate's seq was on the sheet before that rate was saved and does not use it.
-- Rates and claims already stored are not forward-only and come before every later one.
CREATE SEQUENCE rate_order_seq START WITH 1;
ALTER TABLE rate_log ADD COLUMN forward_only BOOLEAN DEFAULT FALSE NOT NULL;
ALTER TABLE rate_log ADD COLUMN seq BIGINT DEFAULT 0 NOT NULL;
ALTER TABLE rate_log ALTER COLUMN seq SET DEFAULT NEXT VALUE FOR rate_order_seq;
ALTER TABLE claim ADD COLUMN rate_seq BIGINT DEFAULT 0 NOT NULL;
ALTER TABLE claim ALTER COLUMN rate_seq SET DEFAULT NEXT VALUE FOR rate_order_seq;

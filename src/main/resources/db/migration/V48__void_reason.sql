-- A sheet's void reasons, in the order added: while a sheet has any, a claim is voided only with one of them.
-- A reason (trimmed) is on a sheet's list at most once.
CREATE TABLE sheet_void_reason (
  sheet_id VARCHAR(200)  NOT NULL REFERENCES sheet(id) ON DELETE CASCADE,
  reason   VARCHAR(250)  NOT NULL,
  position INT           NOT NULL,
  PRIMARY KEY (sheet_id, reason)
);
-- The reason a claim was voided with, from its sheet's list; null when voided without one (or not voided).
ALTER TABLE claim ADD COLUMN void_reason VARCHAR(250);

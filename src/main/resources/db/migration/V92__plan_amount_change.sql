-- A plan's amount changes, oldest first (by id): the new amount and the sheet's today it was set on. The plan's amount
-- column holds the latest; claims already generated keep the amount they were made with.
CREATE TABLE plan_change (
  id         BIGINT AUTO_INCREMENT PRIMARY KEY,
  plan_id    BIGINT         NOT NULL REFERENCES plan(id) ON DELETE CASCADE,
  changed_on DATE           NOT NULL,
  amount     DECIMAL(14, 2) NOT NULL CHECK (amount >= 0)
);
CREATE INDEX plan_change_plan ON plan_change(plan_id, id);

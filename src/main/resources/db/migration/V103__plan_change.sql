-- A plan's amount changes: on a day (the sheet's today) the plan's amount (plan.cents) became cents.
-- The new amount applies to the claims generated from then on; claims already made keep theirs.
CREATE TABLE plan_change (
  id         BIGINT AUTO_INCREMENT PRIMARY KEY,
  plan_id    BIGINT       NOT NULL REFERENCES plan (id),
  changed_on DATE         NOT NULL,
  cents      BIGINT       NOT NULL,
  changed_by VARCHAR(200) NOT NULL
);
CREATE INDEX plan_change_plan ON plan_change (plan_id, id);

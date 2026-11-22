-- A plan's pauses: paused on a day, resumed on a later (or the same) day, or not yet resumed (resumed_on null). A plan
-- date on or after paused_on and before resumed_on is skipped. At most one pause of a plan is open at a time.
CREATE TABLE plan_pause (
  id         BIGINT AUTO_INCREMENT PRIMARY KEY,
  plan_id    BIGINT NOT NULL REFERENCES plan(id) ON DELETE CASCADE,
  paused_on  DATE   NOT NULL,
  resumed_on DATE   NULL
);
CREATE INDEX plan_pause_plan ON plan_pause(plan_id, id);

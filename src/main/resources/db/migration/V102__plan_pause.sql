-- A plan's pauses: paused on a day and resumed on a later (or the same) day; resumed_on is NULL while
-- the plan is paused. A plan date on or after paused_on and before resumed_on is skipped: generate
-- makes nothing for it and the plan's next dates leave it out.
CREATE TABLE plan_pause (
  id         BIGINT AUTO_INCREMENT PRIMARY KEY,
  plan_id    BIGINT       NOT NULL REFERENCES plan (id),
  paused_on  DATE         NOT NULL,
  resumed_on DATE         NULL,
  paused_by  VARCHAR(200) NOT NULL,
  resumed_by VARCHAR(200) NULL
);
CREATE INDEX plan_pause_plan ON plan_pause (plan_id, id);

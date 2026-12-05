-- A plan's pauses: paused_on is the sheet's today when it was paused, resumed_on the sheet's today when it was
-- resumed (NULL while still paused). A plan date on or after paused_on and before resumed_on is skipped, not
-- postponed: generate makes nothing for it and the plan's next dates leave it out.
CREATE TABLE plan_pause (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    plan_id    BIGINT NOT NULL REFERENCES plan (id),
    paused_on  DATE   NOT NULL,
    resumed_on DATE
);
CREATE INDEX plan_pause_plan ON plan_pause (plan_id, id);

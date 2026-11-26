-- A plan's pauses: paused from a day (the sheet's today when paused) until the day it was resumed (NULL while it is
-- still paused). A plan date on or after paused_from and before resumed_on is skipped: generate makes nothing for it
-- and it is left out of the plan's next dates. A plan is paused while it has a pause with no resumed_on.
CREATE TABLE plan_pause (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    sheet_id VARCHAR(200) NOT NULL REFERENCES sheet (id),
    plan_id BIGINT NOT NULL REFERENCES plan (id),
    paused_from DATE NOT NULL,
    resumed_on DATE
);
CREATE INDEX plan_pause_plan ON plan_pause (sheet_id, plan_id);

-- A plan may be paused and resumed. Each pause is a row: the day it was paused (the sheet's today) and the day it
-- was resumed (NULL while it is still paused). A plan date on or after paused_on and before resumed_on is skipped:
-- generate makes nothing for it and it is left out of the plan's next dates.
CREATE TABLE plan_pause (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    sheet_id VARCHAR(200) NOT NULL REFERENCES sheet (id),
    plan_id BIGINT NOT NULL,
    paused_on DATE NOT NULL,
    resumed_on DATE
);
CREATE INDEX plan_pause_plan ON plan_pause (plan_id, id);

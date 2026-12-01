-- A plan's amount may be changed. Each change is a row: the day it was made (the sheet's today) and the new amount.
-- The plan's own amount is updated to the new one, so the claims generated from then on take it; claims already
-- generated keep theirs.
CREATE TABLE plan_change (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    sheet_id VARCHAR(200) NOT NULL REFERENCES sheet (id),
    plan_id BIGINT NOT NULL,
    changed_on DATE NOT NULL,
    amount DECIMAL(15, 2) NOT NULL
);
CREATE INDEX plan_change_plan ON plan_change (plan_id, id);

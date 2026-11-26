-- A plan's amount changes, in the order they were made: the sheet's today when changed and the new amount (two
-- decimals). The plan's amount column holds its current amount, which the claims generated from then on take; claims
-- already generated keep theirs.
CREATE TABLE plan_change (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    sheet_id VARCHAR(200) NOT NULL REFERENCES sheet (id),
    plan_id BIGINT NOT NULL REFERENCES plan (id),
    changed_on DATE NOT NULL,
    amount DECIMAL(14, 2) NOT NULL
);
CREATE INDEX plan_change_plan ON plan_change (sheet_id, plan_id, id);
